package com.justtrack.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.justtrack.app.R

/**
 * A brand's logo, bundled in the app (it has no internet). [tile] set: a one-colour Simple Icons
 * glyph drawn white on the brand's colour. Null: a full-colour app icon shown as it is.
 */
class BrandLogo(@DrawableRes val res: Int, val tile: Color? = null, val ink: Color = Color.White)

private fun glyph(@DrawableRes res: Int, hex: Long) = BrandLogo(res, Color(hex))
private fun icon(@DrawableRes res: Int) = BrandLogo(res)

/** For brands whose own icon is a coloured mark on a dark tile, like Netflix's red N on black. */
private fun mark(@DrawableRes res: Int, tile: Long, ink: Long) = BrandLogo(res, Color(tile), Color(ink))

// More specific names first: "jiomart" before "jio", "apple music" before "apple".
private val brands: List<Pair<List<String>, BrandLogo>> = listOf(
    // Shops
    listOf("amazon prime", "prime video", "primevideo") to icon(R.drawable.logo_primevideo),
    listOf("kindle") to icon(R.drawable.logo_kindle),
    listOf("amazon", "amzn") to icon(R.drawable.logo_amazon),
    listOf("flipkart", "fkrt") to icon(R.drawable.logo_flipkart),
    listOf("myntra") to icon(R.drawable.logo_myntra),
    listOf("meesho") to icon(R.drawable.logo_meesho),
    listOf("ajio") to icon(R.drawable.logo_ajio),
    listOf("reliance digital", "reliancedigital") to icon(R.drawable.logo_reliancedigital),
    listOf("tata 1mg", "1mg") to icon(R.drawable.logo_tata1mg),
    listOf("pharmeasy", "pharm easy") to icon(R.drawable.logo_pharmeasy),
    listOf("apollo 24", "apollo") to icon(R.drawable.logo_apollo),
    listOf("netmeds") to icon(R.drawable.logo_netmeds),
    listOf("nykaa") to icon(R.drawable.logo_nykaa),
    listOf("croma") to icon(R.drawable.logo_croma),
    listOf("tatacliq", "tata cliq") to icon(R.drawable.logo_tatacliq),
    listOf("snapdeal") to icon(R.drawable.logo_snapdeal),
    listOf("olx") to icon(R.drawable.logo_olx),
    listOf("hosteller") to icon(R.drawable.logo_hosteller),
    listOf("redbus") to icon(R.drawable.logo_redbus),
    listOf("abhibus") to icon(R.drawable.logo_abhibus),
    listOf("intrcity") to icon(R.drawable.logo_intrcity),
    listOf("zingbus") to icon(R.drawable.logo_zingbus),
    listOf("nuego") to icon(R.drawable.logo_nuego),
    listOf("irctc") to icon(R.drawable.logo_irctc),
    listOf("zostel") to icon(R.drawable.logo_zostel),
    listOf("gostops") to icon(R.drawable.logo_gostops),
    listOf("hostelworld") to icon(R.drawable.logo_hostelworld),
    listOf("air india", "airindia") to icon(R.drawable.logo_airindia),
    listOf("akasa air", "akasa") to icon(R.drawable.logo_akasa),
    listOf("spicejet") to icon(R.drawable.logo_spicejet),
    listOf("pvr", "inox") to icon(R.drawable.logo_pvr),
    listOf("namma yatri", "nammayatri") to icon(R.drawable.logo_nammayatri),
    listOf("decathlon") to icon(R.drawable.logo_decathlon),
    // Shops you walk into
    listOf("style union", "styleunion") to icon(R.drawable.logo_styleunion),
    listOf("max fashion") to icon(R.drawable.logo_max),
    listOf("reliance trends", "trends") to icon(R.drawable.logo_trends),
    listOf("zudio") to icon(R.drawable.logo_zudio),
    listOf("westside") to icon(R.drawable.logo_westside),
    listOf("pantaloons") to icon(R.drawable.logo_pantaloons),
    listOf("lifestyle") to icon(R.drawable.logo_lifestyle),
    listOf("shoppers stop", "shoppersstop") to icon(R.drawable.logo_shoppersstop),
    listOf("h&m", "hnm") to icon(R.drawable.logo_hm),
    listOf("zara") to icon(R.drawable.logo_zara),
    listOf("uniqlo") to icon(R.drawable.logo_uniqlo),
    listOf("dmart", "d mart", "d-mart") to icon(R.drawable.logo_dmart),
    listOf("more supermarket", "more retail") to icon(R.drawable.logo_more),
    listOf("ratnadeep") to icon(R.drawable.logo_ratnadeep),
    listOf("smart bazaar", "reliance smart") to icon(R.drawable.logo_smartbazaar),
    listOf("star bazaar", "star market") to icon(R.drawable.logo_starbazaar),
    listOf("apollo pharmacy") to icon(R.drawable.logo_apollopharmacy),
    listOf("medplus") to icon(R.drawable.logo_medplus),
    listOf("wellness forever") to icon(R.drawable.logo_wellness),
    listOf("blinkit") to icon(R.drawable.logo_blinkit),
    listOf("zepto") to icon(R.drawable.logo_zepto),
    listOf("jiomart") to icon(R.drawable.logo_jiomart),
    listOf("lenskart") to icon(R.drawable.logo_lenskart),
    listOf("walmart") to icon(R.drawable.logo_walmart),
    listOf("bewakoof") to icon(R.drawable.logo_bewakoof),
    listOf("boat-lifestyle", "boat lifestyle") to icon(R.drawable.logo_boat),
    listOf("purplle") to icon(R.drawable.logo_purplle),
    listOf("pepperfry") to icon(R.drawable.logo_pepperfry),
    listOf("urbanic") to icon(R.drawable.logo_urbanic),
    listOf("bigbasket") to glyph(R.drawable.logo_bigbasket, 0xFFA5CD39),
    listOf("ikea") to glyph(R.drawable.logo_ikea, 0xFF0058A3),
    listOf("ebay") to glyph(R.drawable.logo_ebay, 0xFFE53238),
    listOf("aliexpress") to glyph(R.drawable.logo_aliexpress, 0xFFFF4747),
    listOf("target.com") to glyph(R.drawable.logo_target, 0xFFCC0000),
    listOf("nike") to glyph(R.drawable.logo_nike, 0xFF111111),
    listOf("adidas") to glyph(R.drawable.logo_adidas, 0xFF000000),
    listOf("puma") to glyph(R.drawable.logo_puma, 0xFF242B2F),
    listOf("zara") to glyph(R.drawable.logo_zara, 0xFF000000),
    listOf("hm.com", "h&m") to glyph(R.drawable.logo_handm, 0xFFE50010),
    listOf("uniqlo") to glyph(R.drawable.logo_uniqlo, 0xFFFF0000),
    listOf("instamart") to icon(R.drawable.logo_instamart),
    listOf("eatsure") to icon(R.drawable.logo_eatsure),
    listOf("hungerbox", "hunger box") to icon(R.drawable.logo_hungerbox),
    listOf("ownly") to icon(R.drawable.logo_ownly),
    listOf("toing") to icon(R.drawable.logo_toing),
    listOf("magicpin", "magic pin") to icon(R.drawable.logo_magicpin),
    listOf("blinkit bistro", "bistro by blinkit") to icon(R.drawable.logo_bistro),
    listOf("eatclub", "eat club", "box8") to icon(R.drawable.logo_eatclub),
    listOf("domino") to icon(R.drawable.logo_dominos),
    listOf("mcdonald", "mcdelivery") to icon(R.drawable.logo_mcdonalds),
    listOf("kfc") to icon(R.drawable.logo_kfc),
    listOf("pizza hut", "pizzahut") to icon(R.drawable.logo_pizzahut),
    listOf("burger king", "burgerking") to icon(R.drawable.logo_burgerking),
    listOf("rapido") to icon(R.drawable.logo_rapido),
    listOf("olacabs", "ola cabs", "ola ride") to icon(R.drawable.logo_ola),
    listOf("swiggy") to glyph(R.drawable.logo_swiggy, 0xFFFC8019),
    listOf("zomato") to glyph(R.drawable.logo_zomato, 0xFFE23744),
    listOf("bookmyshow") to glyph(R.drawable.logo_bookmyshow, 0xFFC4242B),
    listOf("tata") to glyph(R.drawable.logo_tata, 0xFF486AAE),
    // Streaming and music
    listOf("netflix") to mark(R.drawable.logo_netflix, 0xFF000000, 0xFFE50914),
    listOf("hotstar") to icon(R.drawable.logo_hotstar),
    listOf("disney") to icon(R.drawable.logo_disneyplus),
    listOf("youtube music", "yt music", "music.youtube") to glyph(R.drawable.logo_youtubemusic, 0xFFFF0000),
    listOf("youtube", "youtu.be") to glyph(R.drawable.logo_youtube, 0xFFFF0000),
    listOf("spotify") to glyph(R.drawable.logo_spotify, 0xFF1ED760),
    listOf("apple music") to glyph(R.drawable.logo_applemusic, 0xFFFA243C),
    listOf("apple tv") to glyph(R.drawable.logo_appletv, 0xFF000000),
    listOf("icloud") to glyph(R.drawable.logo_icloud, 0xFF3693F3),
    listOf("sonyliv", "sony liv") to icon(R.drawable.logo_sonyliv),
    listOf("zee5") to icon(R.drawable.logo_zee5),
    listOf("gaana") to icon(R.drawable.logo_gaana),
    listOf("crunchyroll") to glyph(R.drawable.logo_crunchyroll, 0xFFFF5E00),
    listOf("hbo", "max.com") to glyph(R.drawable.logo_hbomax, 0xFF000000),
    listOf("paramount") to glyph(R.drawable.logo_paramountplus, 0xFF0064FF),
    listOf("audible") to glyph(R.drawable.logo_audible, 0xFFF8991C),
    listOf("twitch") to glyph(R.drawable.logo_twitch, 0xFF9146FF),
    listOf("playstation", "ps plus", "psn") to glyph(R.drawable.logo_playstation, 0xFF0070D1),
    listOf("xbox", "game pass") to icon(R.drawable.logo_xbox),
    listOf("nintendo") to icon(R.drawable.logo_nintendo),
    listOf("steam") to glyph(R.drawable.logo_steam, 0xFF000000),
    listOf("sony") to glyph(R.drawable.logo_sony, 0xFF000000),
    // Apps, AI and tools
    listOf("chatgpt", "openai") to icon(R.drawable.logo_chatgpt),
    listOf("claude", "anthropic") to glyph(R.drawable.logo_claude, 0xFFD97757),
    listOf("gemini") to glyph(R.drawable.logo_googlegemini, 0xFF8E75B2),
    listOf("perplexity") to glyph(R.drawable.logo_perplexity, 0xFF1FB8CD),
    listOf("cursor") to glyph(R.drawable.logo_cursor, 0xFF000000),
    listOf("github", "copilot") to glyph(R.drawable.logo_github, 0xFF181717),
    listOf("gitlab") to glyph(R.drawable.logo_gitlab, 0xFFFC6D26),
    listOf("microsoft", "office 365", "microsoft 365", "outlook", "onedrive") to icon(R.drawable.logo_microsoft),
    listOf("adobe", "photoshop", "lightroom") to icon(R.drawable.logo_adobe),
    listOf("canva") to icon(R.drawable.logo_canva),
    listOf("figma") to glyph(R.drawable.logo_figma, 0xFFF24E1E),
    listOf("notion") to glyph(R.drawable.logo_notion, 0xFF000000),
    listOf("dropbox") to glyph(R.drawable.logo_dropbox, 0xFF0061FF),
    listOf("google one", "google", "gmail") to glyph(R.drawable.logo_google, 0xFF4285F4),
    listOf("linkedin") to icon(R.drawable.logo_linkedin),
    listOf("x premium", "twitter", "x.com") to icon(R.drawable.logo_x),
    listOf("discord", "nitro") to glyph(R.drawable.logo_discord, 0xFF5865F2),
    listOf("telegram") to glyph(R.drawable.logo_telegram, 0xFF26A5E4),
    listOf("whatsapp") to glyph(R.drawable.logo_whatsapp, 0xFF25D366),
    listOf("medium") to glyph(R.drawable.logo_medium, 0xFF000000),
    listOf("patreon") to glyph(R.drawable.logo_patreon, 0xFF000000),
    listOf("duolingo") to glyph(R.drawable.logo_duolingo, 0xFF58CC02),
    listOf("tinder") to glyph(R.drawable.logo_tinder, 0xFFFF6B6B),
    listOf("bumble") to icon(R.drawable.logo_bumble),
    listOf("uber") to glyph(R.drawable.logo_uber, 0xFF000000),
    // Domains, hosting and cloud
    listOf("namecheap") to glyph(R.drawable.logo_namecheap, 0xFFDE3723),
    listOf("godaddy") to glyph(R.drawable.logo_godaddy, 0xFF1BDBDB),
    listOf("hostinger") to glyph(R.drawable.logo_hostinger, 0xFF673DE6),
    listOf("cloudflare") to glyph(R.drawable.logo_cloudflare, 0xFFF38020),
    listOf("vercel") to glyph(R.drawable.logo_vercel, 0xFF000000),
    listOf("netlify") to glyph(R.drawable.logo_netlify, 0xFF000000),
    listOf("digitalocean") to glyph(R.drawable.logo_digitalocean, 0xFF0080FF),
    listOf("supabase") to glyph(R.drawable.logo_supabase, 0xFF3FCF8E),
    listOf("firebase") to glyph(R.drawable.logo_firebase, 0xFFDD2C00),
    // Phone, payments
    listOf("tata play", "tataplay") to icon(R.drawable.logo_tataplay),
    listOf("dish tv", "dishtv", "d2h") to icon(R.drawable.logo_dishtv),
    listOf("sun direct") to icon(R.drawable.logo_sundirect),
    listOf("bsnl") to icon(R.drawable.logo_bsnl),
    listOf("airtel") to glyph(R.drawable.logo_airtel, 0xFFE40000),
    listOf("vi postpaid", "vi prepaid", "vi recharge") to icon(R.drawable.logo_vi),
    listOf("vodafone") to glyph(R.drawable.logo_vodafone, 0xFFE60000),
    listOf("jio") to glyph(R.drawable.logo_jio, 0xFF0A2885),
    listOf("paytm") to glyph(R.drawable.logo_paytm, 0xFF20336B),
    listOf("phonepe") to glyph(R.drawable.logo_phonepe, 0xFF5F259F),
    listOf("zerodha") to glyph(R.drawable.logo_zerodha, 0xFF387ED1),
    listOf("groww") to icon(R.drawable.logo_groww),
    listOf("upstox") to icon(R.drawable.logo_upstox),
    listOf("angel one", "angelone") to icon(R.drawable.logo_angelone),
    listOf("razorpay") to glyph(R.drawable.logo_razorpay, 0xFF0C2451),
    listOf("apple") to glyph(R.drawable.logo_apple, 0xFF000000),
)

/** The logo for a shop or service named in [texts] (names, links), or null when it isn't one we know. */
fun brandLogoFor(vararg texts: String): BrandLogo? {
    val text = texts.joinToString(" ").lowercase()
    if (text.isBlank()) return null
    return brands.firstOrNull { (keys, _) -> keys.any { text.contains(it) } }?.second
}

@Composable
fun BrandLogoImage(logo: BrandLogo, size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size * 0.28f)
    if (logo.tile != null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.size(size).clip(shape).background(logo.tile),
        ) {
            Icon(painterResource(logo.res), contentDescription = null, tint = logo.ink, modifier = Modifier.size(size * 0.58f))
        }
    } else {
        Box(modifier = modifier.size(size).clip(shape).background(Color.White)) {
            Image(painterResource(logo.res), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}


/** A recharge operator's own logo. */
fun operatorLogo(op: com.justtrack.app.domain.RechargeOperator): BrandLogo = when (op) {
    com.justtrack.app.domain.RechargeOperator.JIO -> BrandLogo(R.drawable.logo_jio, Color(0xFF0A2885))
    com.justtrack.app.domain.RechargeOperator.AIRTEL, com.justtrack.app.domain.RechargeOperator.AIRTEL_DTH -> BrandLogo(R.drawable.logo_airtel, Color(0xFFE40000))
    com.justtrack.app.domain.RechargeOperator.VI -> BrandLogo(R.drawable.logo_vi)
    com.justtrack.app.domain.RechargeOperator.BSNL -> BrandLogo(R.drawable.logo_bsnl)
    com.justtrack.app.domain.RechargeOperator.TATA_PLAY -> BrandLogo(R.drawable.logo_tataplay)
    com.justtrack.app.domain.RechargeOperator.DISH_TV -> BrandLogo(R.drawable.logo_dishtv)
    com.justtrack.app.domain.RechargeOperator.SUN_DIRECT -> BrandLogo(R.drawable.logo_sundirect)
}
