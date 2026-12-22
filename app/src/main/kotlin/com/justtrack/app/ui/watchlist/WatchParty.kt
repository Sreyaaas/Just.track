package com.justtrack.app.ui.watchlist

import com.justtrack.app.ui.components.sheetScroll
import com.justtrack.app.ui.components.ModalBottomSheet
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.TransactionDetailRow
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchStatus
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.MovieOuting
import com.justtrack.app.domain.MovieOuting.Platform
import com.justtrack.app.domain.TripSettlementEngine
import com.justtrack.app.ui.components.BrandLogoImage
import com.justtrack.app.ui.components.brandLogoFor
import com.justtrack.app.ui.sections.DayField
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.parseMinor
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalPrivacyBlur
import com.justtrack.app.ui.theme.LocalTrackerColors

/** Everything needed to save one outing; [onSave] does the writing. */
data class OutingDraft(
    val plan: MovieOuting.Plan,
    val platform: Platform?,
    val theatre: String,
    val seats: Int,
    val dayEpoch: Long,
    val accountId: Long?,
    val markWatched: Boolean,
    val rating: Int,
)

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * "Watched with…": the cinema trip for a title. Booked on District, BookMyShow, PVR or at the counter; who came;
 * tickets, snacks and fees; who had the snacks and who's on you. The split shows live and goes to Settle up.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun WatchPartySheet(
    item: WatchItemEntity,
    friends: List<String>,
    accounts: List<AccountEntity>,
    pastTheatres: List<String>,
    onDismiss: () -> Unit,
    onSave: (OutingDraft) -> Unit,
) {
    val context = LocalContext.current
    val masked = LocalPrivacyBlur.current
    val colors = LocalTrackerColors.current
    var platform by remember { mutableStateOf<Platform?>(null) }
    var theatre by remember { mutableStateOf("") }
    var day by remember { mutableLongStateOf(today()) }
    val came = remember { mutableStateListOf<String>().apply { item.recommendedBy.trim().takeIf { it.isNotEmpty() }?.let(::add) } }
    var newName by remember { mutableStateOf("") }
    var tickets by remember { mutableStateOf("") }
    var snacks by remember { mutableStateOf("") }
    var fees by remember { mutableStateOf("") }
    var seats by remember { mutableIntStateOf(0) }
    val noSnacks = remember { mutableStateListOf<String>() }
    val treated = remember { mutableStateListOf<String>() }
    var accountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
    var markWatched by remember { mutableStateOf(item.status != WatchStatus.FINISHED) }
    var rating by remember { mutableIntStateOf(item.rating) }
    var pasteNote by remember { mutableStateOf<String?>(null) }

    fun money(minor: Long) = MoneyFormat.format(minor, accounts.firstOrNull { it.id == accountId }?.currency ?: "INR", masked = masked)
    fun plainAmount(minor: Long) = if (minor <= 0L) "" else MoneyFormat.formatPlainNumber(minor)

    val ticketsMinor = parseMinor(tickets) ?: 0L
    val snacksMinor = parseMinor(snacks) ?: 0L
    val feesMinor = parseMinor(fees) ?: 0L
    val everyone = listOf(MovieOuting.ME) + came
    val plan = MovieOuting.Plan(
        friends = came.toList(),
        ticketsMinor = ticketsMinor,
        snacksMinor = snacksMinor,
        feesMinor = feesMinor,
        snackers = everyone.filter { it !in noSnacks }.toSet().takeIf { it.size < everyone.size && it.isNotEmpty() } ?: emptySet(),
        treated = treated.toSet(),
    )
    val split = MovieOuting.split(plan)

    fun addFriend(name: String) {
        val clean = name.trim().replace(Regex("\\s+"), " ").take(40)
        if (clean.isEmpty() || clean.equals(MovieOuting.ME, ignoreCase = true) || came.any { it.equals(clean, ignoreCase = true) }) return
        came += clean
    }

    // Only read when tapped, so nothing on the clipboard is looked at unasked.
    fun pasteBooking() {
        val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        val booking = MovieOuting.read(text)
        if (booking.totalMinor <= 0L && booking.ticketsMinor <= 0L) {
            pasteNote = "Copy the booking message or email first, then tap again"
            return
        }
        booking.platform?.let { platform = it }
        if (booking.theatre.isNotBlank()) theatre = booking.theatre
        if (booking.seats > 0) seats = booking.seats
        tickets = plainAmount(booking.ticketsMinor)
        snacks = plainAmount(booking.snacksMinor)
        fees = plainAmount(booking.feesMinor)
        pasteNote = buildString {
            append("Read from the booking")
            if (booking.seats > 1 && came.size + 1 < booking.seats) append(": ${booking.seats} seats, add who came")
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.sheetScroll().padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocalMovies, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Watched with…", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(item.title.trim(), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), maxLines = 2)
                }
            }

            OutlinedButton(onClick = { pasteBooking() }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Fill from a copied booking message")
            }
            pasteNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("Booked on")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Platform.entries.forEach { option ->
                        FilterChip(
                            selected = platform == option,
                            onClick = { platform = if (platform == option) null else option },
                            label = { Text(option.label) },
                            leadingIcon = brandLogoFor(option.label)?.let { logo -> { BrandLogoImage(logo, 18.dp) } },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = theatre,
                    onValueChange = { theatre = it.take(60) },
                    label = { Text("Theatre") },
                    placeholder = { Text("PVR Orion Mall") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                val theatres = pastTheatres.filter { !it.equals(theatre.trim(), ignoreCase = true) }.take(6)
                if (theatres.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        theatres.forEach { AssistChip(onClick = { theatre = it }, label = { Text(it) }) }
                    }
                }
            }

            DayField("When", day.takeIf { it != today() }, quick = listOf("Yesterday" to -1L), none = "Today") { picked ->
                day = (picked ?: today()).coerceAtMost(today())
            }

            // Who came: you're always there.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label(if (came.isEmpty()) "Who came" else "Who came · you + ${came.size}")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    (came + friends.filter { f -> came.none { it.equals(f, ignoreCase = true) } }).take(24).forEach { name ->
                        val on = came.any { it.equals(name, ignoreCase = true) }
                        FilterChip(
                            selected = on,
                            onClick = {
                                if (on) {
                                    came.removeAll { it.equals(name, ignoreCase = true) }
                                    treated.removeAll { it.equals(name, ignoreCase = true) }
                                    noSnacks.removeAll { it.equals(name, ignoreCase = true) }
                                } else addFriend(name)
                            },
                            label = { Text(name) },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it.take(40) },
                        placeholder = { Text("Someone else") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { addFriend(newName); newName = "" }, enabled = newName.isNotBlank()) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add")
                    }
                }
            }

            // What it cost.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("What it cost")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tickets, onValueChange = { tickets = it.take(10) }, label = { Text("Tickets") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = snacks, onValueChange = { snacks = it.take(10) }, label = { Text("Snacks") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = fees, onValueChange = { fees = it.take(10) }, label = { Text("Fees") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f),
                    )
                }
                if (seats > 0 || ticketsMinor > 0L) {
                    val count = (came.size + 1).coerceAtLeast(1)
                    Text(
                        listOfNotNull(
                            seats.takeIf { it > 0 }?.let { "$it seats booked" },
                            ticketsMinor.takeIf { it > 0L }?.let { "${money(it / count)} a seat each" },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (snacksMinor > 0L && came.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label("Who had snacks")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        everyone.forEach { name ->
                            val on = name !in noSnacks
                            FilterChip(
                                selected = on,
                                onClick = { if (on) { if (everyone.size - noSnacks.size > 1) noSnacks += name } else noSnacks -= name },
                                label = { Text(if (name == MovieOuting.ME) "You" else name) },
                            )
                        }
                    }
                }
            }

            if (came.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label("On you (they owe nothing)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        came.forEach { name ->
                            val on = treated.any { it.equals(name, ignoreCase = true) }
                            FilterChip(
                                selected = on,
                                onClick = { if (on) treated.removeAll { it.equals(name, ignoreCase = true) } else treated += name },
                                label = { Text(if (on) "🎁 $name" else name) },
                            )
                        }
                    }
                }
            }

            if (accounts.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label("Paid from")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        accounts.forEach { acc -> FilterChip(selected = acc.id == accountId, onClick = { accountId = acc.id }, label = { Text(acc.name) }) }
                    }
                }
            }

            if (item.status != WatchStatus.FINISHED) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Mark as watched", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(checked = markWatched, onCheckedChange = { markWatched = it })
                    }
                    if (markWatched) {
                        Row {
                            (1..5).forEach { star ->
                                Text(
                                    if (star <= rating) "★" else "☆",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = if (star <= rating) androidx.compose.ui.graphics.Color(0xFFF5B400) else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { rating = if (rating == star) 0 else star }.padding(4.dp),
                                )
                            }
                        }
                    }
                }
            }

            // The split, live.
            if (plan.totalMinor > 0L) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(16.dp),
                ) {
                    Row {
                        Text("Total", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                        Text(money(plan.totalMinor), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row {
                        Text("You", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(money(split.mineMinor), style = MaterialTheme.typography.bodyLarge)
                    }
                    came.forEach { name ->
                        val owes = split.shares.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value ?: 0L
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text(
                                if (owes > 0L) "owes ${money(owes)}" else "on you",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = if (owes > 0L) colors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Button(
                enabled = plan.totalMinor > 0L,
                onClick = {
                    onSave(
                        OutingDraft(
                            plan = plan, platform = platform, theatre = theatre.trim(), seats = seats.takeIf { it > 0 } ?: (came.size + 1),
                            dayEpoch = day, accountId = accountId, markWatched = markWatched, rating = rating,
                        ),
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(
                    when {
                        plan.totalMinor <= 0L -> "Add what it cost"
                        split.shares.isEmpty() -> "Save · all on you"
                        else -> "Save and add ${money(split.owedMinor)} to Settle up"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

/** One past outing on the title's card: where, when, who still owes. */
@Composable
internal fun OutingRow(row: TransactionDetailRow) {
    val masked = LocalPrivacyBlur.current
    val colors = LocalTrackerColors.current
    val remaining = TripSettlementEngine.remainingMemberShares(
        type = row.type, tripOwedMinor = row.tripOwedMinor, tripSettledMinor = row.tripSettledMinor,
        tripSplitWith = row.tripSplitWith, tripSplitShares = row.tripSplitShares, tripPaidBy = row.tripPaidBy, tripSettledShares = row.tripSettledShares,
    ).filterValues { it > 0L }
    val people = row.tripSplitWith?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                row.description.removePrefix("🎬 ").substringAfter(" · ", "").ifBlank { "Cinema" },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Text(MoneyFormat.format(row.amountMinor, row.currency, masked = masked), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
        }
        Text(
            listOfNotNull(dayText(row.dateEpochDay), people.takeIf { it.isNotEmpty() }?.joinToString(", ", prefix = "with ")).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (people.isNotEmpty()) {
            Text(
                if (remaining.isEmpty()) "Everyone's paid ✓"
                else remaining.entries.joinToString(" · ") { "${it.key} owes ${MoneyFormat.format(it.value, row.currency, masked = masked)}" },
                style = MaterialTheme.typography.labelMedium,
                color = if (remaining.isEmpty()) colors.income else colors.expense,
            )
        }
    }
}
