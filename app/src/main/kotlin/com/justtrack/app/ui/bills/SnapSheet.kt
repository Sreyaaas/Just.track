package com.justtrack.app.ui.bills

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.AccountEntity
import com.justtrack.app.data.local.CategoryEntity
import com.justtrack.app.data.local.TransactionEntity
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.Snap
import com.justtrack.app.ui.components.BrandLogoImage
import com.justtrack.app.ui.components.brandLogoFor
import com.justtrack.app.ui.sections.AskAi
import com.justtrack.app.ui.sections.Choices
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.FieldLabel
import com.justtrack.app.ui.sections.GroupTitle
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import com.justtrack.app.ui.theme.LocalTrackerColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** What's being sorted: anything, or payments only. Kept outside the page, so it's still there after a trip to the AI app. */
object SnapTarget {
    var anything by mutableStateOf<Boolean?>(null)
    var text by mutableStateOf("")
    var photos by mutableStateOf(emptyList<android.net.Uri>())

    /** Something shared to the app. */
    fun take(text: String, photos: List<android.net.Uri>) {
        this.text = text
        this.photos = photos
        anything = true
        BillScanTarget.open = true
    }

    fun close() {
        anything = null
        text = ""
        photos = emptyList()
    }
}

/**
 * Payments from a screenshot of a payment app, or anything at all from any picture. What comes back is looked
 * over here; payments that are in the app already start unticked.
 */
@Composable
internal fun SnapSheet(
    anything: Boolean, accounts: List<AccountEntity>, categories: List<CategoryEntity>, logged: suspend () -> List<TransactionEntity>,
    onDismiss: () -> Unit, onSave: (List<Snap.Found>, Long?) -> Unit,
) {
    var found by remember { mutableStateOf(emptyList<Snap.Found>()) }
    var here by remember { mutableStateOf(emptySet<Int>()) }
    var off by remember { mutableStateOf(emptySet<Int>()) }
    var note by remember { mutableStateOf<String?>(null) }
    var account by remember { mutableStateOf(accounts.firstOrNull()) }
    LaunchedEffect(found) {
        if (found.isEmpty()) return@LaunchedEffect
        here = Snap.alreadyHere(found, logged(), today())
        off = off + here
    }
    val on = found.filterIndexed { i, _ -> i !in off }
    val money = on.any { it.kind == Snap.Kind.PAID || it.kind == Snap.Kind.RECEIVED }
    val cs = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val shown = remember { com.justtrack.app.data.local.AppPreferences(context).state.value }
    val kinds = remember { snapKinds(shown) }
    EditorSheet(
        if (found.isNotEmpty()) (if (found.size == 1) "Found 1 thing" else "Found ${found.size} things") else if (anything) "Sort out anything" else "Catch up on payments", onDismiss,
        canSave = on.isNotEmpty() && (!money || account != null),
        onSave = if (found.isEmpty()) null else ({ onSave(on, account?.id) }),
    ) {
        if (found.isEmpty()) {
            Text(
                if (anything) snapAbout(kinds)
                else "Forgot to log for a few days? Screenshot your history in Google Pay, PhonePe, Paytm or your bank app, as many as you need. Every payment comes back, and the ones you've logged already are spotted.",
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
            )
            if (SnapTarget.text.isNotBlank()) Surface(shape = RoundedCornerShape(14.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Text(SnapTarget.text, style = MaterialTheme.typography.bodyMedium, maxLines = 5, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(14.dp))
            }
            Text("Crop out account numbers first: the AI app sees whatever you send it.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            AskAi(
                prompt = {
                    val now = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, yyyy-MM-dd", java.util.Locale.ENGLISH))
                    if (anything) Snap.anythingPrompt(now, categories.map { it.name }, SnapTarget.text, kinds) else Snap.paymentsPrompt(now, categories.map { it.name })
                },
                note = note, photos = true, given = SnapTarget.photos,
            ) { answer ->
                val all = Snap.read(answer, today())
                found = all.filter { it.kind in kinds }
                if (found.isEmpty()) note = if (all.isEmpty()) "Nothing to use in what you copied. Copy the AI's whole answer and try again." else "There's nothing in it that has a page here."
            }
            return@EditorSheet
        }
        if (here.isNotEmpty()) Text("${here.size} ${if (here.size == 1) "looks" else "look"} logged already, so ${if (here.size == 1) "it's" else "they're"} left out.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        Snap.Kind.entries.forEach { kind ->
            val rows = found.withIndex().filter { it.value.kind == kind }
            if (rows.isEmpty()) return@forEach
            Column {
                GroupTitle(kind.title)
                rows.forEach { (i, f) ->
                    val ticked = i !in off
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { off = if (ticked) off + i else off - i }.padding(vertical = 7.dp).alpha(if (ticked) 1f else 0.5f)) {
                        Checkbox(checked = ticked, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
                        remember(f) { brandLogoFor(f.name, f.who) }?.let { BrandLogoImage(it, 30.dp, Modifier.padding(end = 0.dp)) }
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(f.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val about = listOfNotNull(
                                if (i in here) "logged already" else null,
                                f.day?.let(::dayText) ?: if (kind == Snap.Kind.PAID || kind == Snap.Kind.RECEIVED) "today" else null,
                                if (kind == Snap.Kind.BILL && f.every.isBlank() && Snap.Kind.PROMISE !in kinds) "every month" else null,
                                f.who.takeIf { it.isNotBlank() && !it.equals(f.name, ignoreCase = true) }, f.code.takeIf { it.isNotBlank() },
                                if (kind == Snap.Kind.PAID) matchCategory(f.category, categories)?.name else null,
                            ).joinToString(" · ")
                            if (about.isNotEmpty()) Text(about, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        f.amountMinor?.let { Text(MoneyFormat.format(it, account?.currency ?: "INR"), style = MaterialTheme.typography.bodyLarge, color = if (kind == Snap.Kind.RECEIVED) LocalTrackerColors.current.income else Color.Unspecified) }
                    }
                }
            }
        }
        if (money && accounts.size > 1) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FieldLabel("Which account?")
            Choices(accounts, account, { it.name }) { account = it }
        }
    }
}

/** What a picture can be sorted into on this phone: only pages that are on. */
internal fun snapKinds(prefs: com.justtrack.app.data.local.UserPreferences): Set<Snap.Kind> =
    Snap.kindsWith(
        bills = prefs.shows(com.justtrack.app.data.local.Feature.BILLS), coupons = prefs.shows(com.justtrack.app.data.local.Feature.CARDS),
        onMe = prefs.shows(com.justtrack.app.data.local.Feature.ON_ME), places = prefs.shows(com.justtrack.app.data.local.Feature.PLACES),
        lists = prefs.shows(com.justtrack.app.data.local.Feature.LISTS),
    )

private fun snapAbout(kinds: Set<Snap.Kind>): String {
    val examples = listOfNotNull(
        if (Snap.Kind.PROMISE in kinds) "a wedding invite" else null, if (Snap.Kind.PROMISE in kinds) "a notice from school" else null,
        if (Snap.Kind.BILL in kinds) "an electricity bill" else null, if (Snap.Kind.REFUND in kinds) "a refund mail" else null,
        if (Snap.Kind.COUPON in kinds) "an offer" else null, if (Snap.Kind.PLACE in kinds) "a friend's list of places" else null, "a payment message",
    )
    val pages = listOfNotNull(
        "your entries", if (Snap.Kind.BILL in kinds) "Bills" else null, if (Snap.Kind.COUPON in kinds) "Coupons" else null, if (Snap.Kind.PROMISE in kinds) "On me" else null,
        if (Snap.Kind.TODO in kinds) "Lists" else null, if (Snap.Kind.PLACE in kinds) "Places" else null,
    )
    return examples.joinToString(", ").replaceFirstChar { it.uppercase() } + ". It works out what's in it and puts each thing where it belongs: " + pages.joinToString(", ") + "."
}

/** One of the other things a picture can be used for. */
@Composable
internal fun SnapCard(icon: ImageVector, title: String, about: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerLow, modifier = modifier) {
        Column(Modifier.padding(14.dp)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(cs.secondaryContainer)) {
                Icon(icon, contentDescription = null, tint = cs.onSecondaryContainer, modifier = Modifier.size(20.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp))
            Text(about, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** A paper bill with a light passing over it, and each line turning into its category. */
@Composable
internal fun ScanningBill(split: Boolean) {
    val cs = MaterialTheme.colorScheme
    val ink = Color(0xFF2B2A27)
    val soft = Color(0xFF85817A)
    val sweep by rememberInfiniteTransition(label = "scan").animateFloat(0.12f, 0.88f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse), label = "scan")
    val torn = remember {
        GenericShape { size, _ ->
            val tooth = 12f
            moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height - tooth)
            var x = size.width
            var down = true
            while (x > 0f) { x -= tooth; lineTo(x.coerceAtLeast(0f), if (down) size.height else size.height - tooth); down = !down }
            close()
        }
    }
    val rows = if (split) listOf(Triple("Paneer tikka", "You, Meera", 0xFF2E7D6B), Triple("Butter naan x4", "Everyone", 0xFF8E5BD6), Triple("Cold coffee", "Kabir", 0xFFE6862A))
    else listOf(Triple("Atta 5 kg", "Groceries", 0xFF2E9E57), Triple("Dish soap", "Household", 0xFF2E7DD7), Triple("Chips", "Snacks", 0xFFE6862A))
    val prices = if (split) listOf("320", "180", "150") else listOf("285", "110", "40")
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(cs.primaryContainer, cs.surfaceContainerLow))).padding(top = 22.dp),
    ) {
        Box(
            Modifier.width(272.dp).clip(torn).background(Color(0xFFFCFBF7)).drawWithContent {
                drawContent()
                val y = size.height * sweep
                val band = 26.dp.toPx()
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x3325A56A), Color.Transparent), startY = y - band, endY = y + band), topLeft = Offset(0f, y - band), size = Size(size.width, band * 2))
                drawRect(Color(0xFF25A56A), topLeft = Offset(0f, y), size = Size(size.width, 1.5.dp.toPx()))
            }.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row {
                    Text(if (split) "Dinner" else "Super Market", style = MaterialTheme.typography.titleSmall, color = ink, modifier = Modifier.weight(1f))
                    Text(if (split) "650" else "435", style = MaterialTheme.typography.titleSmall, color = ink)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(soft.copy(alpha = 0.35f)))
                rows.forEachIndexed { i, (name, where, shade) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, style = MaterialTheme.typography.bodySmall, color = ink, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(where, style = MaterialTheme.typography.labelSmall, color = Color(shade), maxLines = 1, modifier = Modifier.clip(CircleShape).background(Color(shade).copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 2.dp))
                        Text(prices[i], style = MaterialTheme.typography.bodySmall, color = ink, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(38.dp))
                    }
                }
            }
        }
    }
}

/** Opens [ai] with the photos and the question together. False when the app isn't here or doesn't take pictures. */
internal fun sendWithPhotos(context: android.content.Context, ai: Assistant, prompt: String, photos: List<android.net.Uri>): Boolean {
    val send = android.content.Intent(if (photos.size == 1) android.content.Intent.ACTION_SEND else android.content.Intent.ACTION_SEND_MULTIPLE).apply {
        type = "image/*"
        setPackage(ai.pkg)
        putExtra(android.content.Intent.EXTRA_TEXT, prompt)
        if (photos.size == 1) putExtra(android.content.Intent.EXTRA_STREAM, photos.single()) else putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, ArrayList(photos))
        clipData = android.content.ClipData.newRawUri(null, photos.first()).apply { photos.drop(1).forEach { addItem(android.content.ClipData.Item(it)) } }
        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(send) }.isFailure) return false
    android.widget.Toast.makeText(context, "Send it. If the question isn't there, paste it: it's copied", android.widget.Toast.LENGTH_LONG).show()
    return true
}
