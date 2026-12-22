package com.justtrack.app.ui.wishlist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.data.local.WishlistItemEntity
import com.justtrack.app.data.local.WishlistStatus
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.ui.sections.EditorSheet
import com.justtrack.app.ui.sections.SmallButton
import com.justtrack.app.ui.theme.LocalPrivacyBlur

/** Everything on a tag is printed in this, on any of the papers, in light or dark. */
internal val TagInk = Color(0xFF1B1426)

private val papers = listOf(0xFFFFCB45, 0xFFFF93B4, 0xFF86E0C0, 0xFF97C4FF, 0xFFC8A8FF, 0xFFFFA873).map(::Color)

/** A wish keeps its colour for good. Ones added one after another never share it. */
internal fun paperOf(item: WishlistItemEntity): Color = papers[((item.id % papers.size) + papers.size).toInt() % papers.size]

/** A shop's swing tag: the corners cut off at the string end, and a hole punched through. */
internal object TagShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val cut = 26.dp.toPx()
        val r = 22.dp.toPx()
        val body = Path().apply {
            moveTo(cut, 0f)
            lineTo(size.width - r, 0f); quadraticTo(size.width, 0f, size.width, r)
            lineTo(size.width, size.height - r); quadraticTo(size.width, size.height, size.width - r, size.height)
            lineTo(cut, size.height); lineTo(0f, size.height - cut); lineTo(0f, cut); close()
        }
        val hole = Path().apply { addOval(Rect(Offset(20.dp.toPx(), size.height / 2), 6.5.dp.toPx())) }
        Outline.Generic(Path().apply { op(body, hole, PathOperation.Difference) })
    }
}

/** The loud bit at the top: what it all adds up to, on paper that suits the shelf you're looking at. */
@Composable
internal fun WishHero(status: WishlistStatus, count: Int, total: String, onPlay: (() -> Unit)?) {
    val (from, to) = when (status) {
        WishlistStatus.WAITING -> Color(0xFFD6246E) to Color(0xFF7A2BD6)
        WishlistStatus.BOUGHT -> Color(0xFF5B2BD9) to Color(0xFF1B63D1)
        WishlistStatus.SKIPPED -> Color(0xFF0B7A55) to Color(0xFF0B5F74)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Brush.linearGradient(listOf(from, to))).drawBehind { sprinkles() }.padding(22.dp),
    ) {
        Text(
            when (status) {
                WishlistStatus.WAITING -> if (count == 1) "One thing you're dreaming of" else "$count things you're dreaming of"
                WishlistStatus.BOUGHT -> if (count == 1) "One wish came true" else "$count wishes came true"
                WishlistStatus.SKIPPED -> if (count == 1) "You walked away once" else "You walked away $count times"
            },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White,
        )
        Text(total, fontSize = if (total.length > 11) 26.sp else 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, softWrap = false)
        Text(
            when (status) {
                WishlistStatus.WAITING -> "for all of it"
                WishlistStatus.BOUGHT -> "spent on things you really wanted"
                WishlistStatus.SKIPPED -> "still yours, because you didn't"
            },
            style = MaterialTheme.typography.bodyLarge, color = Color.White,
        )
        if (onPlay != null) Surface(onClick = onPlay, shape = CircleShape, color = Color(0xFFFFCB45), contentColor = TagInk, modifier = Modifier.padding(top = 12.dp)) {
            Text("This or that?", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        }
    }
}

/** Paper scraps, thrown at the right-hand side where there's no writing. */
private fun DrawScope.sprinkles() {
    val scraps = listOf(0.70f to 0.16f, 0.82f to 0.30f, 0.94f to 0.14f, 0.76f to 0.52f, 0.91f to 0.50f, 0.68f to 0.80f, 0.84f to 0.74f, 0.96f to 0.84f, 0.59f to 0.93f)
    scraps.forEachIndexed { i, (x, y) ->
        val at = Offset(size.width * x, size.height * y)
        val color = papers[i % papers.size]
        val s = (7 + i % 3 * 4).dp.toPx()
        rotate(i * 37f, at) {
            when (i % 3) {
                0 -> drawRoundRect(color, at - Offset(s / 2, s), Size(s, s * 2), CornerRadius(s / 3))
                1 -> drawCircle(color, s * 0.6f, at)
                else -> drawPath(heart(at, s * 1.5f), color)
            }
        }
    }
}

private fun heart(at: Offset, s: Float) = Path().apply {
    moveTo(at.x, at.y + s * 0.6f)
    cubicTo(at.x - s * 1.2f, at.y - s * 0.2f, at.x - s * 0.5f, at.y - s, at.x, at.y - s * 0.35f)
    cubicTo(at.x + s * 0.5f, at.y - s, at.x + s * 1.2f, at.y - s * 0.2f, at.x, at.y + s * 0.6f)
    close()
}

/** A rubber stamp across a tag. */
@Composable
internal fun Stamp(text: String, modifier: Modifier = Modifier, color: Color = TagInk) {
    Text(
        text.uppercase(), color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1,
        modifier = modifier.rotate(-7f).border(BorderStroke(2.dp, color), RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** Two wishes at a time, keep the one you want more. Whatever is left standing is what you really want. */
@Composable
internal fun ThisOrThat(items: List<WishlistItemEntity>, onDismiss: () -> Unit, onCrown: (WishlistItemEntity) -> Unit) {
    // Eight at most, so it's over before it's boring. Fixed when it opens, so nothing swaps under your thumb.
    val line = remember { items.shuffled().take(8) }
    var champion by remember { mutableStateOf(line.first()) }
    var round by remember { mutableStateOf(1) }
    val rival = line.getOrNull(round)
    EditorSheet(if (rival == null) "We have a winner" else "This or that?", onDismiss) {
        if (rival == null) {
            Contender(champion, Modifier.fillMaxWidth(), null) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(44.dp))
            }
            Text("Out of ${line.size}, this is the one you want most.", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onCrown(champion) }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Text(if (champion.coolDownDays == 1) "Done" else "Make it a must have", modifier = Modifier.padding(vertical = 6.dp))
            }
            if (champion.coolDownDays != 1) SmallButton("Leave it as it is", filled = false, onClick = onDismiss)
        } else {
            Text("Tap the one you want more. $round of ${line.size - 1}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Contender(champion, Modifier.fillMaxWidth().rotate(-1.5f), { round++ })
            Text("or", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Contender(rival, Modifier.fillMaxWidth().rotate(1.5f), { champion = rival; round++ })
        }
    }
}

@Composable
private fun Contender(item: WishlistItemEntity, modifier: Modifier, onPick: (() -> Unit)?, extra: @Composable ColumnScope.() -> Unit = {}) {
    val paper = paperOf(item)
    val inside: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(start = 40.dp, end = 24.dp, top = 22.dp, bottom = 22.dp)) {
            extra()
            ShopBadge(item.storeName, item.url, size = 40.dp)
            Text(item.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(MoneyFormat.format(item.priceMinor, item.currency, masked = LocalPrivacyBlur.current), style = MaterialTheme.typography.titleMedium)
        }
    }
    if (onPick == null) Surface(shape = TagShape, color = paper, contentColor = TagInk, modifier = modifier) { inside() }
    else Surface(onClick = onPick, shape = TagShape, color = paper, contentColor = TagInk, modifier = modifier) { inside() }
}

/** The three shelves, as one bar. */
@Composable
internal fun WishTabs(counts: Map<WishlistStatus, Int>, selected: WishlistStatus, onPick: (WishlistStatus) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(cs.surfaceContainerHigh).padding(4.dp)) {
        WishlistStatus.entries.forEach { status ->
            val on = status == selected
            Surface(selected = on, onClick = { onPick(status) }, shape = CircleShape, color = if (on) cs.inverseSurface else Color.Transparent, contentColor = if (on) cs.inverseOnSurface else cs.onSurfaceVariant, modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 11.dp)) {
                    Text(tabName(status), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                    Spacer(Modifier.width(5.dp))
                    Text("${counts[status] ?: 0}", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
