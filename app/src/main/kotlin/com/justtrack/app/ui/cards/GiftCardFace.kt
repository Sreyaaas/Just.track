package com.justtrack.app.ui.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.ui.components.BrandLogo
import com.justtrack.app.ui.components.BrandLogoImage

/** A brand's own colours for its gift card, when we know them; else a rich pair picked from the name. */
internal fun giftColors(vararg names: String): Pair<Color, Color> {
    val text = names.joinToString(" ").lowercase()
    val known = listOf(
        listOf("amazon") to (0xFF232F3E to 0xFF37475A),
        listOf("flipkart") to (0xFF2874F0 to 0xFF1A4FB8),
        listOf("myntra") to (0xFFFF3F6C to 0xFFC2185B),
        listOf("swiggy") to (0xFFFC8019 to 0xFFE0571A),
        listOf("zomato") to (0xFFE23744 to 0xFFB0202D),
        listOf("starbucks") to (0xFF00704A to 0xFF0B4D35),
        listOf("nykaa") to (0xFFFC2779 to 0xFFB5175A),
        listOf("ajio") to (0xFF2C4152 to 0xFF1B2A36),
        listOf("bookmyshow", "book my show") to (0xFFF84464 to 0xFFB8203F),
        listOf("pvr", "inox") to (0xFFFFC72C to 0xFFE09A00),
        listOf("croma") to (0xFF0BA39A to 0xFF06706A),
        listOf("tanishq") to (0xFF7A1F2B to 0xFF4E111A),
        listOf("decathlon") to (0xFF0082C3 to 0xFF005A8C),
        listOf("uber") to (0xFF111111 to 0xFF333333),
        listOf("apple", "itunes") to (0xFF1C1C1E to 0xFF48484A),
        listOf("google play") to (0xFF01875F to 0xFF0B5F46),
        listOf("big basket", "bigbasket") to (0xFF84C225 to 0xFF5A8A12),
        listOf("lifestyle") to (0xFFF26522 to 0xFFB8430F),
        listOf("westside", "zara", "shoppers stop") to (0xFF1A1A1A to 0xFF3D3D3D),
        listOf("pantaloons", "trends", "max") to (0xFFD71920 to 0xFF9C0F14),
        listOf("makemytrip") to (0xFFE8252A to 0xFF0A5BC4),
        listOf("cred") to (0xFF0D0D0D to 0xFF2A2A2A),
    ).firstOrNull { (keys, _) -> keys.any { it in text } }?.second
    if (known != null) return Color(known.first) to Color(known.second)
    val palette = listOf(
        0xFF5B3CC4 to 0xFF2E1A7A, 0xFF0F766E to 0xFF064E47, 0xFFB45309 to 0xFF7C2D12, 0xFF1D4ED8 to 0xFF1E3A8A,
        0xFFBE185D to 0xFF831843, 0xFF15803D to 0xFF14532D, 0xFF7E22CE to 0xFF4C1D95, 0xFF334155 to 0xFF0F172A,
    )
    val (a, b) = palette[(text.hashCode() and 0x7fffffff) % palette.size]
    return Color(a) to Color(b)
}

/**
 * A gift card drawn like a real one, the way CRED shows them: the brand's colours, its logo on a white tile, the
 * balance large, the code hidden but for its last four, and when it runs out.
 */
@Composable
internal fun GiftCardFace(
    name: String,
    balance: String,
    logo: BrandLogo?,
    code: String?,
    badge: String?,
    footer: String?,
    used: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val (a, b) = giftColors(name)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(1.7f)
            .clip(RoundedCornerShape(22.dp))
            .graphicsLayer { alpha = if (used) 0.55f else 1f }
            .background(Brush.linearGradient(listOf(a, b)))
            .clickable(onClick = onClick),
    ) {
        // Soft rings in the corner, like the shine on a printed card.
        Box(Modifier.size(220.dp).offset(x = 170.dp, y = (-90).dp).border(36.dp, Color.White.copy(alpha = 0.06f), CircleShape))
        Box(Modifier.size(140.dp).offset(x = 230.dp, y = 90.dp).background(Color.White.copy(alpha = 0.05f), CircleShape))
        Column(Modifier.fillMaxSize().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color.White)) {
                    if (logo != null) BrandLogoImage(logo, 36.dp)
                    else Text(name.trim().take(1).uppercase(), color = a, fontWeight = FontWeight.Black, fontSize = 22.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("GIFT CARD", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold))
                }
                if (badge != null) Text(
                    badge, color = b, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Text("BALANCE", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp))
            Text(balance, color = Color.White, style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                if (code != null) Text(code, color = Color.White.copy(alpha = 0.85f), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 2.sp), modifier = Modifier.weight(1f))
                else Spacer(Modifier.weight(1f))
                if (footer != null) Text(footer, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** A coupon's outline: a ticket with a bite out of the top and bottom where the stub tears off. */
internal class TicketShape(private val stub: Dp, private val bite: Dp = 9.dp, private val corner: Dp = 18.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { corner.toPx() }
        val x = with(density) { stub.toPx() }
        val n = with(density) { bite.toPx() }
        val body = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r, r))) }
        val bites = Path().apply {
            addOval(Rect(Offset(x, 0f), n))
            addOval(Rect(Offset(x, size.height), n))
        }
        return Outline.Generic(Path().apply { op(body, bites, PathOperation.Difference) })
    }
}

/**
 * A coupon as a ticket: a coloured stub with the brand and what it's worth, then the details, with the tear line
 * between them.
 */
@Composable
internal fun CouponTicket(
    title: String,
    brand: String,
    logo: BrandLogo?,
    icon: ImageVector,
    value: String?,
    kindLabel: String,
    subtitle: String,
    subtitleWarn: Boolean,
    faded: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val (a, b) = giftColors(brand, title)
    val stub = 92.dp
    Surface(
        onClick = onClick,
        shape = TicketShape(stub),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = if (faded) 0.6f else 1f },
    ) {
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.width(stub).fillMaxHeight().background(Brush.verticalGradient(listOf(a, b))).padding(vertical = 14.dp, horizontal = 8.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(Color.White)) {
                    if (logo != null) BrandLogoImage(logo, 32.dp) else Icon(icon, contentDescription = null, tint = a, modifier = Modifier.size(20.dp))
                }
                if (value != null) Text(value, color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, modifier = Modifier.padding(top = 8.dp))
                Text(kindLabel.uppercase(), color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp))
            }
            // The tear line.
            DashedLine(Modifier.fillMaxHeight().padding(vertical = 12.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotEmpty()) Text(
                    subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (subtitleWarn) com.justtrack.app.ui.theme.LocalTrackerColors.current.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                content()
            }
        }
    }
}

@Composable
private fun DashedLine(modifier: Modifier) {
    val color = MaterialTheme.colorScheme.outlineVariant
    androidx.compose.foundation.Canvas(modifier.width(1.dp)) {
        var y = 0f
        val dash = 6.dp.toPx()
        while (y < size.height) {
            drawLine(color, Offset(0f, y), Offset(0f, (y + dash).coerceAtMost(size.height)), strokeWidth = 1.dp.toPx())
            y += dash * 2
        }
    }
}

/**
 * Metro without a card: the map, the planner and your rides are here for anyone, even with a paper token or a QR
 * ticket. Close it to hide it.
 */
@Composable
internal fun MetroNoCardTile(onOpen: (city: String?) -> Unit, onHide: () -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF6A1B9A))) {
                    Icon(Icons.Rounded.DirectionsSubway, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Metro", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text("Map, routes and next train · no card needed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onHide) { Icon(Icons.Rounded.Close, contentDescription = "Hide metro", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                listOf("Bengaluru", "Mumbai", "Delhi").forEach { city ->
                    SuggestionChip(onClick = { onOpen(city.lowercase()) }, label = { Text(city) })
                }
            }
        }
    }
}
