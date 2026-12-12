package com.justtrack.app.ui.wishlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.ui.components.BrandLogoImage
import com.justtrack.app.ui.components.brandLogoFor

/** A shop's badge: its colours and a short mark, drawn in the app (no images to download). */
internal data class Shop(val mark: String, val background: Color, val foreground: Color)

private val shops: List<Pair<List<String>, Shop>> = listOf(
    listOf("amazon", "amzn") to Shop("a", Color(0xFF232F3E), Color(0xFFFF9900)),
    listOf("flipkart", "fkrt") to Shop("F", Color(0xFF2874F0), Color(0xFFFFE11B)),
    listOf("myntra") to Shop("M", Color(0xFFFF3F6C), Color.White),
    listOf("meesho") to Shop("m", Color(0xFF9F2089), Color.White),
    listOf("ajio") to Shop("A", Color(0xFF2C4152), Color.White),
    listOf("nykaa") to Shop("N", Color(0xFFFC2779), Color.White),
    listOf("croma") to Shop("C", Color(0xFF12DAA8), Color.Black),
    listOf("reliancedigital", "reliance digital") to Shop("rd", Color(0xFFE42529), Color.White),
    listOf("tatacliq", "tata cliq") to Shop("C", Color(0xFF000000), Color.White),
    listOf("snapdeal") to Shop("s", Color(0xFFE40046), Color.White),
    listOf("decathlon") to Shop("D", Color(0xFF0082C3), Color.White),
    listOf("ikea") to Shop("IK", Color(0xFF0058A3), Color(0xFFFFDB00)),
    listOf("apple") to Shop("", Color(0xFF1D1D1F), Color.White),
    listOf("blinkit") to Shop("b", Color(0xFFF8CB46), Color(0xFF0C831F)),
    listOf("zepto") to Shop("z", Color(0xFF3D0C6B), Color.White),
    listOf("bigbasket") to Shop("bb", Color(0xFF84C225), Color.White),
    listOf("swiggy", "instamart") to Shop("S", Color(0xFFFC8019), Color.White),
    listOf("zomato") to Shop("z", Color(0xFFE23744), Color.White),
    listOf("jiomart") to Shop("J", Color(0xFF0078AD), Color.White),
    listOf("lenskart") to Shop("L", Color(0xFF000042), Color(0xFF00BAC6)),
    listOf("boat-lifestyle", "boat lifestyle", "boAt") to Shop("b", Color.Black, Color(0xFFE41E26)),
    listOf("bewakoof") to Shop("B", Color(0xFFFDD835), Color.Black),
    listOf("purplle") to Shop("P", Color(0xFF7B2C8F), Color.White),
    listOf("firstcry") to Shop("F", Color(0xFFFF7043), Color.White),
    listOf("pepperfry") to Shop("P", Color(0xFFF26522), Color.White),
    listOf("urbanic") to Shop("U", Color.Black, Color.White),
    listOf("hm.com", "h&m") to Shop("HM", Color(0xFFE50010), Color.White),
    listOf("zara") to Shop("Z", Color.Black, Color.White),
    listOf("uniqlo") to Shop("U", Color(0xFFFF0000), Color.White),
    listOf("nike") to Shop("N", Color.Black, Color.White),
    listOf("adidas") to Shop("A", Color.Black, Color.White),
    listOf("puma") to Shop("P", Color.Black, Color.White),
    listOf("ebay") to Shop("e", Color.White, Color(0xFFE53238)),
    listOf("aliexpress") to Shop("Ali", Color(0xFFE62E04), Color.White),
    listOf("walmart") to Shop("W", Color(0xFF0071CE), Color(0xFFFFC220)),
    listOf("target.com") to Shop("T", Color(0xFFCC0000), Color.White),
    listOf("bestbuy", "best buy") to Shop("BB", Color(0xFF0046BE), Color(0xFFFFE000)),
    listOf("steam") to Shop("S", Color(0xFF171A21), Color.White),
    listOf("playstation") to Shop("PS", Color(0xFF003791), Color.White),
)

/** The shop for a store name or link, or null when it isn't one we know. */
internal fun shopFor(storeName: String, url: String): Shop? {
    val text = "$storeName $url".lowercase()
    return shops.firstOrNull { (keys, _) -> keys.any { text.contains(it.lowercase()) } }?.second
}

@Composable
internal fun ShopBadge(storeName: String, url: String, size: Dp = 36.dp, modifier: Modifier = Modifier) {
    brandLogoFor(storeName, url)?.let {
        BrandLogoImage(it, size, modifier)
        return
    }
    val shop = shopFor(storeName, url)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(shop?.background ?: MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        if (shop == null || shop.mark.isEmpty()) {
            Icon(Icons.Rounded.Storefront, contentDescription = null, tint = shop?.foreground ?: MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(size * 0.55f))
        } else {
            Text(
                shop.mark,
                color = shop.foreground,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * if (shop.mark.length > 2) 0.32f else if (shop.mark.length == 2) 0.38f else 0.5f).sp,
                maxLines = 1,
            )
        }
    }
}
