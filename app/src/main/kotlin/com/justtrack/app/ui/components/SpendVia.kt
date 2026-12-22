package com.justtrack.app.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsSubway
import androidx.compose.material.icons.rounded.ElectricRickshaw
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justtrack.app.R

/**
 * The app or way an expense went through: Swiggy for food, Rapido for a ride. Saved on the entry
 * as [key], so it can be shown and added up.
 */
class Via(
    val key: String,
    val label: String,
    /** Words in a note that mean this one. */
    val words: List<String> = listOf(key),
    val logo: BrandLogo? = null,
    val icon: ImageVector? = null,
    /** For one with no logo: a letter on this colour. */
    val tile: Color? = null,
    /** Its Android app: when it's on the phone, its own icon is drawn. */
    val pkg: String? = null,
    /** A shop you walk into, not an app: offered when "online" is off. */
    val store: Boolean = false,
)

private fun shop(key: String, label: String, logo: Int, vararg words: String) =
    Via(key, label, listOf(label.lowercase()) + words, logo = BrandLogo(logo), store = true)

/** Shops people walk into, offered when it wasn't bought online. Untick any in Settings → Apps on expenses. */
private val clothesShops = listOf(
    shop("styleunion", "Style Union", R.drawable.logo_styleunion, "styleunion"),
    Via("max", "Max", listOf("max fashion", "max store"), logo = BrandLogo(R.drawable.logo_max), store = true),
    shop("trends", "Trends", R.drawable.logo_trends, "reliance trends"),
    shop("zudio", "Zudio", R.drawable.logo_zudio),
    shop("westside", "Westside", R.drawable.logo_westside),
    shop("pantaloons", "Pantaloons", R.drawable.logo_pantaloons),
    shop("lifestyle", "Lifestyle", R.drawable.logo_lifestyle),
    shop("shoppersstop", "Shoppers Stop", R.drawable.logo_shoppersstop, "shoppers stop"),
    shop("hm", "H&M", R.drawable.logo_hm, "h&m", "hnm"),
    shop("zara", "Zara", R.drawable.logo_zara),
    shop("uniqlo", "Uniqlo", R.drawable.logo_uniqlo),
    shop("decathlon", "Decathlon", R.drawable.logo_decathlon),
)
private val groceryShops = listOf(
    shop("dmart", "DMart", R.drawable.logo_dmart, "d mart", "d-mart"),
    Via("more", "More", listOf("more supermarket", "more store"), logo = BrandLogo(R.drawable.logo_more), store = true),
    shop("ratnadeep", "Ratnadeep", R.drawable.logo_ratnadeep),
    shop("smartbazaar", "Smart Bazaar", R.drawable.logo_smartbazaar, "reliance smart"),
    shop("starbazaar", "Star", R.drawable.logo_starbazaar, "star bazaar", "star market"),
)
private val medicineShops = listOf(
    shop("apollopharmacy", "Apollo Pharmacy", R.drawable.logo_apollopharmacy, "apollo pharmacy"),
    shop("medplus", "MedPlus", R.drawable.logo_medplus),
    shop("wellness", "Wellness Forever", R.drawable.logo_wellness, "wellness forever"),
)

enum class ViaGroup(val label: String) {
    FOOD("Food, ordered online"),
    GROCERIES("Groceries"),
    TRANSPORT("Rides"),
    TRAVEL("Trips and stays"),
    SHOPPING("Shopping"),
    TECH("Gadgets and tech"),
    MEDICINE("Medicines"),
    TICKETS("Movies and events"),
}

private val food = listOf(
    Via("swiggy", "Swiggy", logo = BrandLogo(R.drawable.logo_swiggy, Color(0xFFFC8019)), pkg = "in.swiggy.android"),
    Via("zomato", "Zomato", logo = BrandLogo(R.drawable.logo_zomato, Color(0xFFE23744)), pkg = "com.application.zomato"),
    Via("ownly", "Ownly", listOf("ownly"), logo = BrandLogo(R.drawable.logo_ownly), pkg = "com.ownly.customer"),
    Via("toing", "toing", listOf("toing"), logo = BrandLogo(R.drawable.logo_toing), pkg = "in.swiggy.android.toing"),
    Via("magicpin", "magicpin", listOf("magicpin", "magic pin"), logo = BrandLogo(R.drawable.logo_magicpin), pkg = "com.magicpin.local"),
    Via("bistro", "Bistro", listOf("blinkit bistro", "bistro by blinkit", "bistro app"), logo = BrandLogo(R.drawable.logo_bistro), pkg = "com.blinkit.bistro"),
    Via("zeptocafe", "Zepto Café", listOf("zepto cafe", "zepto café", "zeptocafe"), logo = BrandLogo(R.drawable.logo_zepto)),
    Via("swish", "Swish", tile = Color(0xFF6C2BD9), pkg = "com.swishapp"),
    Via("eatsure", "EatSure", logo = BrandLogo(R.drawable.logo_eatsure)),
    Via("eatclub", "EatClub", listOf("eatclub", "eat club", "box8"), logo = BrandLogo(R.drawable.logo_eatclub), pkg = "com.poncho.eatclub"),
    // Chains people order from on their own apps.
    Via("dominos", "Domino's", listOf("dominos", "domino's", "domino"), logo = BrandLogo(R.drawable.logo_dominos), pkg = "com.Dominos"),
    Via("mcdonalds", "McDonald's", listOf("mcdonalds", "mcdonald's", "mcd", "mcdelivery"), logo = BrandLogo(R.drawable.logo_mcdonalds), pkg = "com.il.mcdelivery"),
    Via("kfc", "KFC", logo = BrandLogo(R.drawable.logo_kfc), pkg = "com.yum.kfc"),
    Via("pizzahut", "Pizza Hut", listOf("pizza hut", "pizzahut"), logo = BrandLogo(R.drawable.logo_pizzahut), pkg = "com.phdv.universal"),
    Via("burgerking", "Burger King", listOf("burger king", "burgerking"), logo = BrandLogo(R.drawable.logo_burgerking), pkg = "in.burgerking.android"),
    Via("hungerbox", "HungerBox", listOf("hungerbox", "hunger box"), logo = BrandLogo(R.drawable.logo_hungerbox)),
    // Only food-delivery apps here. Blinkit, Zepto and the like sit under Groceries; anyone who
    // orders snacks from them can add them to this list in Settings → Apps on expenses.
)

private val groceries = listOf(
    Via("blinkit", "Blinkit", logo = BrandLogo(R.drawable.logo_blinkit)),
    Via("zepto", "Zepto", logo = BrandLogo(R.drawable.logo_zepto)),
    Via("instamart", "Instamart", logo = BrandLogo(R.drawable.logo_instamart)),
    Via("bigbasket", "BigBasket", listOf("bigbasket", "bb now"), logo = BrandLogo(R.drawable.logo_bigbasket, Color(0xFFA5CD39))),
    Via("jiomart", "JioMart", logo = BrandLogo(R.drawable.logo_jiomart)),
    Via("amazonnow", "Amazon Now", listOf("amazon now", "amazonnow", "amazon fresh"), logo = BrandLogo(R.drawable.logo_amazon)),
    Via("store", "Store", listOf("store", "kirana", "shop"), icon = Icons.Rounded.Storefront),
)

private val transport = listOf(
    Via("uber", "Uber", logo = BrandLogo(R.drawable.logo_uber, Color(0xFF000000))),
    Via("rapido", "Rapido", logo = BrandLogo(R.drawable.logo_rapido)),
    Via("ola", "Ola", logo = BrandLogo(R.drawable.logo_ola)),
    Via("nammayatri", "Namma Yatri", listOf("namma yatri", "nammayatri"), logo = BrandLogo(R.drawable.logo_nammayatri)),
    Via("auto", "Auto", listOf("auto"), icon = Icons.Rounded.ElectricRickshaw),
    Via("bus", "Bus", listOf("bus", "bmtc"), icon = Icons.Rounded.DirectionsBus),
    Via("metro", "Metro", listOf("metro"), icon = Icons.Rounded.DirectionsSubway),
    Via("train", "Train", listOf("train", "irctc"), icon = Icons.Rounded.Train),
)

private val shopping = listOf(
    Via("amazon", "Amazon", listOf("amazon", "amzn"), logo = BrandLogo(R.drawable.logo_amazon)),
    Via("flipkart", "Flipkart", logo = BrandLogo(R.drawable.logo_flipkart)),
    Via("myntra", "Myntra", logo = BrandLogo(R.drawable.logo_myntra)),
    Via("meesho", "Meesho", logo = BrandLogo(R.drawable.logo_meesho), pkg = "com.meesho.supply"),
    Via("ajio", "Ajio", logo = BrandLogo(R.drawable.logo_ajio)),
    Via("nykaa", "Nykaa", logo = BrandLogo(R.drawable.logo_nykaa)),
    Via("store", "Store", listOf("store", "mall", "shop"), icon = Icons.Rounded.Storefront),
)

private val travel = listOf(
    Via("makemytrip", "MakeMyTrip", listOf("makemytrip", "mmt"), logo = BrandLogo(R.drawable.logo_makemytrip)),
    Via("goibibo", "Goibibo", logo = BrandLogo(R.drawable.logo_goibibo)),
    Via("cleartrip", "Cleartrip", logo = BrandLogo(R.drawable.logo_cleartrip)),
    Via("bookingcom", "Booking.com", listOf("booking.com", "bookingcom"), logo = BrandLogo(R.drawable.logo_booking)),
    Via("agoda", "Agoda", logo = BrandLogo(R.drawable.logo_agoda)),
    Via("airbnb", "Airbnb", logo = BrandLogo(R.drawable.logo_airbnb)),
    Via("ixigo", "ixigo", logo = BrandLogo(R.drawable.logo_ixigo)),
    Via("easemytrip", "EaseMyTrip", logo = BrandLogo(R.drawable.logo_easemytrip)),
    Via("irctc", "IRCTC", logo = BrandLogo(R.drawable.logo_irctc)),
    Via("redbus", "redBus", logo = BrandLogo(R.drawable.logo_redbus)),
    Via("abhibus", "AbhiBus", logo = BrandLogo(R.drawable.logo_abhibus)),
    Via("intrcity", "IntrCity SmartBus", listOf("intrcity", "intr city"), logo = BrandLogo(R.drawable.logo_intrcity)),
    Via("zingbus", "zingbus", logo = BrandLogo(R.drawable.logo_zingbus)),
    Via("nuego", "NueGo", logo = BrandLogo(R.drawable.logo_nuego)),
    Via("oyo", "OYO", logo = BrandLogo(R.drawable.logo_oyo)),
    Via("zostel", "Zostel", logo = BrandLogo(R.drawable.logo_zostel)),
    Via("hosteller", "The Hosteller", listOf("hosteller", "the hosteller"), logo = BrandLogo(R.drawable.logo_hosteller)),
    Via("gostops", "goSTOPS", listOf("gostops", "go stops"), logo = BrandLogo(R.drawable.logo_gostops)),
    Via("hostelworld", "Hostelworld", logo = BrandLogo(R.drawable.logo_hostelworld)),
    Via("indigo", "IndiGo", logo = BrandLogo(R.drawable.logo_indigo)),
    Via("airindia", "Air India", listOf("air india", "airindia"), logo = BrandLogo(R.drawable.logo_airindia)),
    Via("akasa", "Akasa Air", listOf("akasa", "akasa air"), logo = BrandLogo(R.drawable.logo_akasa)),
    Via("spicejet", "SpiceJet", logo = BrandLogo(R.drawable.logo_spicejet)),
)

private val tech = listOf(
    Via("amazon", "Amazon", listOf("amazon", "amzn"), logo = BrandLogo(R.drawable.logo_amazon)),
    Via("flipkart", "Flipkart", logo = BrandLogo(R.drawable.logo_flipkart)),
    Via("croma", "Croma", logo = BrandLogo(R.drawable.logo_croma)),
    Via("reliancedigital", "Reliance Digital", listOf("reliance digital", "reliancedigital"), logo = BrandLogo(R.drawable.logo_reliancedigital)),
    Via("vijaysales", "Vijay Sales", listOf("vijay sales", "vijaysales"), logo = BrandLogo(R.drawable.logo_vijaysales)),
    Via("apple", "Apple", logo = BrandLogo(R.drawable.logo_apple, Color(0xFF000000))),
    Via("samsung", "Samsung", logo = BrandLogo(R.drawable.logo_samsung)),
    Via("olx", "OLX", logo = BrandLogo(R.drawable.logo_olx)),
    Via("zepto", "Zepto", logo = BrandLogo(R.drawable.logo_zepto)),
    Via("blinkit", "Blinkit", logo = BrandLogo(R.drawable.logo_blinkit)),
    Via("store", "Store", listOf("store", "shop"), icon = Icons.Rounded.Storefront),
)

private val medicine = listOf(
    Via("tata1mg", "Tata 1mg", listOf("1mg", "tata 1mg"), logo = BrandLogo(R.drawable.logo_tata1mg)),
    Via("pharmeasy", "PharmEasy", listOf("pharmeasy", "pharm easy"), logo = BrandLogo(R.drawable.logo_pharmeasy)),
    Via("apollo", "Apollo 24|7", listOf("apollo"), logo = BrandLogo(R.drawable.logo_apollo)),
    Via("netmeds", "Netmeds", logo = BrandLogo(R.drawable.logo_netmeds)),
    Via("blinkit", "Blinkit", logo = BrandLogo(R.drawable.logo_blinkit)),
    Via("zepto", "Zepto", logo = BrandLogo(R.drawable.logo_zepto)),
    Via("store", "Store", listOf("store", "chemist", "pharmacy", "medical shop"), icon = Icons.Rounded.Storefront),
)

private val tickets = listOf(
    Via("bookmyshow", "BookMyShow", listOf("bookmyshow", "bms"), logo = BrandLogo(R.drawable.logo_bookmyshow, Color(0xFFC4242B))),
    Via("district", "District", listOf("district", "paytm insider", "insider.in"), logo = BrandLogo(R.drawable.logo_district)),
    Via("pvr", "PVR INOX", listOf("pvr", "inox"), logo = BrandLogo(R.drawable.logo_pvr)),
    Via("counter", "At the counter", listOf("counter", "box office"), icon = Icons.Rounded.Storefront),
)

private val all: Map<String, Via> = (food + groceries + transport + shopping + travel + tech + medicine + tickets + clothesShops + groceryShops + medicineShops).associateBy { it.key }

object SpendVia {
    /** Which apps to offer for a category, from its name. Null: none. */
    fun groupFor(categoryName: String?): ViaGroup? {
        if (!com.justtrack.app.Experiments.ON) return null
        val n = categoryName?.lowercase() ?: return null
        return when {
            listOf("grocer", "vegetable", "fruit", "milk", "provision").any { it in n } -> ViaGroup.GROCERIES
            listOf("food", "eat", "restaurant", "snack", "lunch", "dinner", "breakfast", "cafe", "café", "drink").any { it in n } -> ViaGroup.FOOD
            listOf("accommodation", "accomodation", "hostel", "lodging", "long travel", "long trip", "trip", "flight", "hotel", "stay", "vacation", "holiday", "tour", "booking", "outstation").any { it in n } -> ViaGroup.TRAVEL
            listOf("tech", "electronic", "gadget", "mobile", "phone", "laptop", "computer").any { it in n } -> ViaGroup.TECH
            listOf("transport", "travel", "cab", "taxi", "commute", "ride", "auto").any { it in n } -> ViaGroup.TRANSPORT
            listOf("medic", "pharma", "chemist").any { it in n } -> ViaGroup.MEDICINE
            listOf("movie", "cinema", "film", "entertainment", "event", "concert", "show").any { it in n } -> ViaGroup.TICKETS
            listOf("shopping", "clothes", "clothing", "fashion", "gift", "present", "beauty", "cosmetic", "skincare", "personal care", "household", "furniture", "decor", "book", "stationery", "toy").any { it in n } -> ViaGroup.SHOPPING
            else -> null
        }
    }

    /** Apps people added themselves, by group (Settings → Apps on expenses). */
    var custom by androidx.compose.runtime.mutableStateOf<Map<ViaGroup, List<String>>>(emptyMap())

    fun customKey(name: String) = "c_" + name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "")

    /** A shop added by hand is saved with a leading "@", so it shows with the shops, not the apps. */
    const val SHOP_MARK = "@"

    private fun customVia(name: String): Via {
        val store = name.trim().startsWith(SHOP_MARK)
        val label = name.trim().removePrefix(SHOP_MARK).trim()
        return Via(customKey(label), label, listOf(label.lowercase()), tile = Color(if (store) 0xFF6B5B95 else 0xFF4E6B5E), store = store)
    }

    /** The order people put each group's apps in (Settings → Apps on expenses), by key. Unlisted ones follow. */
    var order by androidx.compose.runtime.mutableStateOf<Map<ViaGroup, List<String>>>(emptyMap())

    fun options(group: ViaGroup): List<Via> {
        val list = builtIn(group) + custom[group].orEmpty().map(::customVia)
        val mine = order[group].orEmpty()
        if (mine.isEmpty()) return list
        return list.sortedBy { v -> mine.indexOf(v.key).let { if (it < 0) Int.MAX_VALUE else it } }
    }

    private fun orderPrefs(context: android.content.Context) = context.getSharedPreferences("via_order", android.content.Context.MODE_PRIVATE)

    fun loadOrder(context: android.content.Context) {
        val p = orderPrefs(context)
        order = ViaGroup.entries.mapNotNull { g -> p.getString(g.name, null)?.split(',')?.filter { it.isNotBlank() }?.let { g to it } }.toMap()
    }

    fun saveOrder(context: android.content.Context, group: ViaGroup, keys: List<String>) {
        orderPrefs(context).edit().putString(group.name, keys.joinToString(",")).apply()
        order = order + (group to keys)
    }

    fun builtIn(group: ViaGroup): List<Via> = when (group) {
        ViaGroup.FOOD -> food
        ViaGroup.GROCERIES -> groceries + groceryShops
        ViaGroup.TRANSPORT -> transport
        ViaGroup.SHOPPING -> shopping + clothesShops
        ViaGroup.TRAVEL -> travel
        ViaGroup.TECH -> tech
        ViaGroup.MEDICINE -> medicine + medicineShops
        ViaGroup.TICKETS -> tickets
    }

    /** Ways that aren't an app: shown when "online" is off. */
    val OFFLINE = setOf("store", "auto", "bus", "metro", "dinein", "counter")

    fun onlineLabel(group: ViaGroup): String = when (group) {
        ViaGroup.FOOD, ViaGroup.GROCERIES, ViaGroup.MEDICINE -> "Ordered online"
        ViaGroup.TRANSPORT -> "Booked on an app"
        ViaGroup.TRAVEL, ViaGroup.TICKETS -> "Booked online"
        ViaGroup.SHOPPING, ViaGroup.TECH -> "Bought online"
    }

    fun of(key: String?): Via? = if (!com.justtrack.app.Experiments.ON) null else key?.let { k -> all[k] ?: custom.values.flatten().map(::customVia).firstOrNull { it.key == k } }

    /** True for ways that aren't an app: a shop, an auto, the bus. */
    fun isOffline(via: Via) = via.store || via.key in OFFLINE

    /** Shops added by hand show with the offline ways; the built-in "Store" stays last, for any other shop. */
    fun offlineOptions(group: ViaGroup): List<Via> {
        val list = options(group).filter(::isOffline)
        val generic = list.filter { it.key == "store" }
        return list.filterNot { it.key == "store" } + generic
    }

    /** Apps things get ordered on for a friend, most common first. */
    val forFriends: List<Via> = listOf(
        "amazon", "flipkart", "swiggy", "zomato", "blinkit", "zepto", "instamart", "myntra", "meesho", "ajio", "nykaa", "bigbasket",
        "uber", "rapido", "ola", "bookmyshow", "district", "irctc", "redbus", "makemytrip",
    ).mapNotNull { all[it] }

    /** The one of [forFriends] a note names. */
    fun guessForFriend(note: String): Via? {
        val text = note.lowercase()
        if (text.isBlank()) return null
        return forFriends.firstOrNull { via -> via.words.any { word -> Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(text) } }
    }

    /** The option a note names, like "rapido to office". */
    fun guess(group: ViaGroup, note: String): Via? {
        val text = note.lowercase()
        if (text.isBlank()) return null
        return options(group).firstOrNull { via -> via.words.any { word -> Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(text) } }
    }
}

/** A via's little picture: its logo, icon, or first letter on its colour. */
@Composable
fun ViaMark(via: Via, size: Dp, modifier: Modifier = Modifier) {
    if (InstalledAppIcon(via.pkg, size, modifier)) return
    when {
        via.logo != null -> BrandLogoImage(via.logo, size, modifier)
        via.icon != null -> Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(MaterialTheme.colorScheme.secondaryContainer),
        ) {
            Icon(via.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(size * 0.62f))
        }
        else -> Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(via.tile ?: MaterialTheme.colorScheme.primary),
        ) {
            Text(via.label.take(1), color = Color.White, fontWeight = FontWeight.Black, fontSize = (size.value * 0.5f).sp)
        }
    }
}

/** One pickable app: a small rounded card with its logo and name. */
@Composable
fun ViaChip(via: Via, selected: Boolean, onClick: () -> Unit) {
    val border by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "via")
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, border),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 5.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
        ) {
            ViaMark(via, 22.dp)
            Text(
                via.label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** A yes/no chip in the same row, like "Ordered online". */
@Composable
fun ViaToggle(label: String, on: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (on) 1.5.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Icon(
                if (on) androidx.compose.material.icons.Icons.Rounded.CheckCircle else androidx.compose.material.icons.Icons.Rounded.DeliveryDining,
                contentDescription = null,
                tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium))
        }
    }
}

/** An app with a tick, for choosing which apps are offered. */
@Composable
fun ViaCheckChip(via: Via, checked: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 5.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
        ) {
            ViaMark(via, 22.dp, Modifier.then(if (checked) Modifier else Modifier.alpha(0.4f)))
            Text(via.label, style = MaterialTheme.typography.labelMedium)
            Icon(
                if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = if (checked) "Shown" else "Hidden",
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** In a row, just before an amount: the app it went through, if any, and a little gap. */
@Composable
fun ViaBadge(viaKey: String?) {
    val via = SpendVia.of(viaKey) ?: return
    ViaMark(via, 18.dp)
    androidx.compose.foundation.layout.Spacer(Modifier.size(width = 6.dp, height = 1.dp))
}
