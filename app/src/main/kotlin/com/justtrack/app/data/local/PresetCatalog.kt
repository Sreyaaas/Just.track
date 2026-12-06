package com.justtrack.app.data.local

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.CurrencyBitcoin
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Egg
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Icecream
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.LocalPizza
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RamenDining
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SmokingRooms
import androidx.compose.material.icons.rounded.Soap
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector

object PresetCatalog {
    val defaultAccounts: List<AccountEntity> = listOf(
        AccountEntity(
            name = "Bank account",
            initialBalanceMinor = 0L,
            currency = "INR",
            iconKey = "bank",
            colorHex = 0xFF2979FFL,
            sortOrder = 0,
        ),
        AccountEntity(
            name = "Cash",
            initialBalanceMinor = 0L,
            currency = "INR",
            iconKey = "wallet",
            colorHex = 0xFF2E9E5BL,
            sortOrder = 1,
        ),
    )

    val defaultCategories: List<CategoryEntity> = listOf(
        // Core Monefy expense categories + user custom expense categories (deduplicated)
        CategoryEntity(name = "Food", type = CategoryType.EXPENSE, iconKey = "food", colorHex = 0xFF4CAF50L, pinnedForWidget = true, sortOrder = 0),
        CategoryEntity(name = "Transport", type = CategoryType.EXPENSE, iconKey = "transport", colorHex = 0xFF2196F3L, pinnedForWidget = true, sortOrder = 1),
        CategoryEntity(name = "Petrol", type = CategoryType.EXPENSE, iconKey = "petrol", colorHex = 0xFFFF9800L, isCustom = true, pinnedForWidget = true, sortOrder = 2),
        CategoryEntity(name = "Friends", type = CategoryType.EXPENSE, iconKey = "friends", colorHex = 0xFF9C27B0L, isCustom = true, pinnedForWidget = true, sortOrder = 3),
        CategoryEntity(name = "Sourav", type = CategoryType.EXPENSE, iconKey = "person", colorHex = 0xFF00BCD4L, isCustom = true, pinnedForWidget = true, sortOrder = 4),
        CategoryEntity(name = "House", type = CategoryType.EXPENSE, iconKey = "house", colorHex = 0xFF795548L, sortOrder = 5),
        CategoryEntity(name = "Car", type = CategoryType.EXPENSE, iconKey = "car", colorHex = 0xFF3F51B5L, sortOrder = 6),
        CategoryEntity(name = "Health", type = CategoryType.EXPENSE, iconKey = "health", colorHex = 0xFFF44336L, sortOrder = 7),
        CategoryEntity(name = "Sports", type = CategoryType.EXPENSE, iconKey = "sports", colorHex = 0xFF009688L, sortOrder = 8),
        CategoryEntity(name = "Entertainment", type = CategoryType.EXPENSE, iconKey = "entertainment", colorHex = 0xFFE91E63L, sortOrder = 9),
        CategoryEntity(name = "Eggs", type = CategoryType.EXPENSE, iconKey = "eggs", colorHex = 0xFFFFB300L, isCustom = true, sortOrder = 10),
        CategoryEntity(name = "Ts.Books", type = CategoryType.EXPENSE, iconKey = "books", colorHex = 0xFF5C6BC0L, isCustom = true, sortOrder = 11),
        CategoryEntity(name = "College works", type = CategoryType.EXPENSE, iconKey = "school", colorHex = 0xFF26A69AL, isCustom = true, sortOrder = 12),
        CategoryEntity(name = "Tech related", type = CategoryType.EXPENSE, iconKey = "tech", colorHex = 0xFF607D8BL, isCustom = true, sortOrder = 13),
        CategoryEntity(name = "Trip", type = CategoryType.EXPENSE, iconKey = "trip", colorHex = 0xFF03A9F4L, isCustom = true, sortOrder = 14),
        CategoryEntity(name = "Gifts", type = CategoryType.EXPENSE, iconKey = "gifts", colorHex = 0xFFEC407AL, sortOrder = 15),
        CategoryEntity(name = "Toiletry", type = CategoryType.EXPENSE, iconKey = "toiletry", colorHex = 0xFF8BC34AL, sortOrder = 16),
        CategoryEntity(name = "Bills", type = CategoryType.EXPENSE, iconKey = "bills", colorHex = 0xFFAB47BCL, sortOrder = 17),
        CategoryEntity(name = "Clothes", type = CategoryType.EXPENSE, iconKey = "clothes", colorHex = 0xFF7E57C2L, sortOrder = 18),
        CategoryEntity(name = "Eating out", type = CategoryType.EXPENSE, iconKey = "food", colorHex = 0xFFFF7043L, sortOrder = 19),
        CategoryEntity(name = "Taxi", type = CategoryType.EXPENSE, iconKey = "taxi", colorHex = 0xFFFBC02DL, sortOrder = 20),
        CategoryEntity(name = "Communications", type = CategoryType.EXPENSE, iconKey = "phone", colorHex = 0xFF29B6F6L, sortOrder = 21),
        CategoryEntity(name = "Pets", type = CategoryType.EXPENSE, iconKey = "pets", colorHex = 0xFF8D6E63L, sortOrder = 22),
        // Income categories (Monefy defaults + exact custom spellings)
        CategoryEntity(name = "Salary", type = CategoryType.INCOME, iconKey = "work", colorHex = 0xFF2E9E5BL, sortOrder = 0),
        CategoryEntity(name = "Deposits", type = CategoryType.INCOME, iconKey = "bank", colorHex = 0xFF00897BL, sortOrder = 1),
        CategoryEntity(name = "Savings", type = CategoryType.INCOME, iconKey = "savings", colorHex = 0xFF43A047L, sortOrder = 2),
        CategoryEntity(name = "Friends(recieve)", type = CategoryType.INCOME, iconKey = "receive", colorHex = 0xFF7CB342L, isCustom = true, sortOrder = 3),
        CategoryEntity(name = "Sourav(recieve)", type = CategoryType.INCOME, iconKey = "receive", colorHex = 0xFF26C6DAL, isCustom = true, sortOrder = 4),
    )

    private val dynamicPalette = listOf(
        0xFFEF5350L,
        0xFFEC407AL,
        0xFFAB47BCL,
        0xFF7E57C2L,
        0xFF5C6BC0L,
        0xFF42A5F5L,
        0xFF26A69AL,
        0xFF66BB6AL,
        0xFFFFA726L,
        0xFF8D6E63L,
    )

    fun colorForName(name: String): Long {
        val idx = (name.lowercase().hashCode() and 0x7FFFFFFF) % dynamicPalette.size
        return dynamicPalette[idx]
    }

    fun guessIconKey(name: String, type: CategoryType): String {
        val lower = name.lowercase()
        return when {
            "food" in lower || "meal" in lower || "eat" in lower -> "food"
            "egg" in lower -> "eggs"
            "petrol" in lower || "fuel" in lower || "gas" in lower -> "petrol"
            "car" in lower -> "car"
            "taxi" in lower || "cab" in lower || "auto" in lower -> "taxi"
            "transport" in lower || "bus" in lower || "metro" in lower -> "transport"
            "friend" in lower && "rec" in lower -> "receive"
            "sourav" in lower && "rec" in lower -> "receive"
            "friend" in lower -> "friends"
            "sourav" in lower -> "person"
            "book" in lower -> "books"
            "college" in lower || "school" in lower || "study" in lower -> "school"
            "tech" in lower || "laptop" in lower -> "tech"
            "trip" in lower || "travel" in lower -> "trip"
            "gift" in lower -> "gifts"
            "house" in lower || "rent" in lower || "home" in lower -> "house"
            "sport" in lower || "gym" in lower || "football" in lower -> "sports"
            "health" in lower || "med" in lower -> "health"
            "entertain" in lower || "movie" in lower -> "entertainment"
            "toilet" in lower || "soap" in lower -> "toiletry"
            "bill" in lower -> "bills"
            "cloth" in lower || "shop" in lower -> "clothes"
            "phone" in lower || "comm" in lower -> "phone"
            "pet" in lower -> "pets"
            "salary" in lower -> "work"
            "saving" in lower -> "savings"
            type == CategoryType.INCOME -> "receive"
            else -> "star"
        }
    }
}

object CategoryIconCatalog {
    data class IconOption(val key: String, val label: String, val icon: ImageVector)

    val options: List<IconOption> = listOf(
        // Food & Drinks
        IconOption("food", "Food", Icons.Rounded.Restaurant),
        IconOption("fastfood", "Fast Food", Icons.Rounded.Fastfood),
        IconOption("pizza", "Pizza", Icons.Rounded.LocalPizza),
        IconOption("ramen", "Ramen", Icons.Rounded.RamenDining),
        IconOption("bakery", "Bakery", Icons.Rounded.BakeryDining),
        IconOption("coffee", "Coffee", Icons.Rounded.Coffee),
        IconOption("icecream", "Dessert", Icons.Rounded.Icecream),
        IconOption("cake", "Cake", Icons.Rounded.Cake),
        IconOption("delivery", "Delivery", Icons.Rounded.DeliveryDining),
        IconOption("drinks", "Drinks", Icons.Rounded.LocalBar),
        IconOption("grocery", "Grocery", Icons.Rounded.LocalGroceryStore),
        IconOption("cart", "Mart", Icons.Rounded.ShoppingCart),
        IconOption("eggs", "Eggs", Icons.Rounded.Egg),

        // Transport & Travel
        IconOption("transport", "Transport", Icons.Rounded.DirectionsTransit),
        IconOption("petrol", "Petrol", Icons.Rounded.LocalGasStation),
        IconOption("ev", "EV Charge", Icons.Rounded.EvStation),
        IconOption("car", "Car", Icons.Rounded.DirectionsCar),
        IconOption("taxi", "Taxi", Icons.Rounded.LocalTaxi),
        IconOption("bike", "Bike", Icons.Rounded.TwoWheeler),
        IconOption("cycle", "Cycling", Icons.Rounded.DirectionsBike),
        IconOption("bus", "Bus", Icons.Rounded.DirectionsBus),
        IconOption("trip", "Trip", Icons.Rounded.FlightTakeoff),
        IconOption("luggage", "Luggage", Icons.Rounded.Luggage),
        IconOption("hotel", "Hotel", Icons.Rounded.Hotel),
        IconOption("beach", "Beach", Icons.Rounded.BeachAccess),

        // People & Lifestyle
        IconOption("friends", "Friends", Icons.Rounded.Group),
        IconOption("person", "Person", Icons.Rounded.Person),
        IconOption("family", "Family", Icons.Rounded.People),
        IconOption("charity", "Charity", Icons.Rounded.VolunteerActivism),
        IconOption("shopping", "Shop", Icons.Rounded.ShoppingBag),
        IconOption("clothes", "Clothes", Icons.Rounded.Checkroom),
        IconOption("gifts", "Gifts", Icons.Rounded.CardGiftcard),
        IconOption("party", "Party", Icons.Rounded.Celebration),
        IconOption("salon", "Grooming", Icons.Rounded.Spa),
        IconOption("smoke", "Smoking", Icons.Rounded.SmokingRooms),
        IconOption("pets", "Pets", Icons.Rounded.Pets),
        IconOption("heart", "Heart", Icons.Rounded.Favorite),

        // Entertainment & Tech
        IconOption("entertainment", "Fun", Icons.Rounded.Movie),
        IconOption("games", "Games", Icons.Rounded.SportsEsports),
        IconOption("gamepad", "Arcade", Icons.Rounded.Gamepad),
        IconOption("music", "Music", Icons.Rounded.MusicNote),
        IconOption("headphones", "Audio", Icons.Rounded.Headphones),
        IconOption("art", "Creative", Icons.Rounded.Palette),
        IconOption("camera", "Photo", Icons.Rounded.CameraAlt),
        IconOption("subs", "Subs", Icons.Rounded.Subscriptions),
        IconOption("tech", "Tech", Icons.Rounded.Computer),
        IconOption("phone", "Phone", Icons.Rounded.PhoneAndroid),
        IconOption("devices", "Gadgets", Icons.Rounded.Devices),
        IconOption("cloud", "Cloud", Icons.Rounded.Cloud),
        IconOption("wifi", "Internet", Icons.Rounded.Wifi),

        // Home, Bills & Utilities
        IconOption("house", "House", Icons.Rounded.Home),
        IconOption("apartment", "Rent", Icons.Rounded.Apartment),
        IconOption("bills", "Bills", Icons.AutoMirrored.Rounded.ReceiptLong),
        IconOption("bolt", "Power", Icons.Rounded.Bolt),
        IconOption("water", "Water", Icons.Rounded.WaterDrop),
        IconOption("toiletry", "Toiletry", Icons.Rounded.Soap),
        IconOption("cleaning", "Clean", Icons.Rounded.CleaningServices),
        IconOption("laundry", "Laundry", Icons.Rounded.LocalLaundryService),
        IconOption("repair", "Repairs", Icons.Rounded.Build),
        IconOption("alerts", "Alerts", Icons.Rounded.NotificationsActive),

        // Health, Fitness & Education
        IconOption("health", "Health", Icons.Rounded.MedicalServices),
        IconOption("pharmacy", "Medicine", Icons.Rounded.LocalPharmacy),
        IconOption("sports", "Sports", Icons.Rounded.SportsSoccer),
        IconOption("gym", "Fitness", Icons.Rounded.FitnessCenter),
        IconOption("yoga", "Wellness", Icons.Rounded.SelfImprovement),
        IconOption("sleep", "Sleep", Icons.Rounded.Bedtime),
        IconOption("books", "Books", Icons.Rounded.AutoStories),
        IconOption("school", "College", Icons.Rounded.School),

        // Finance & Income
        IconOption("work", "Work", Icons.Rounded.Work),
        IconOption("savings", "Savings", Icons.Rounded.Savings),
        IconOption("invest", "Invest", Icons.Rounded.TrendingUp),
        IconOption("receive", "Receive", Icons.AutoMirrored.Rounded.CallReceived),
        IconOption("bank", "Bank", Icons.Rounded.AccountBalance),
        IconOption("wallet", "Wallet", Icons.Rounded.AccountBalanceWallet),
        IconOption("card", "Card", Icons.Rounded.CreditCard),
        IconOption("cash", "Cash", Icons.Rounded.Payments),
        IconOption("money", "Money", Icons.Rounded.AttachMoney),
        IconOption("crypto", "Crypto", Icons.Rounded.CurrencyBitcoin),
        IconOption("sparkles", "Bonus", Icons.Rounded.AutoAwesome),
        IconOption("star", "Other", Icons.Rounded.Star),
    )

    private val map = options.associateBy { it.key }

    fun iconFor(key: String?): ImageVector = map[key]?.icon ?: Icons.Rounded.Star

    val presetColors: List<Long> = listOf(
        0xFF4CAF50L, 0xFF2196F3L, 0xFFFF9800L, 0xFF9C27B0L,
        0xFF00BCD4L, 0xFF795548L, 0xFF3F51B5L, 0xFFF44336L,
        0xFF009688L, 0xFFE91E63L, 0xFFFFB300L, 0xFF5C6BC0L,
        0xFF607D8BL, 0xFF03A9F4L, 0xFF8BC34AL, 0xFF7E57C2L,
    )
}
