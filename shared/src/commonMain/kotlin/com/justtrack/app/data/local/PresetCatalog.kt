package com.justtrack.app.data.local

/** Starter accounts and categories, and guesses for icons and colours of new ones. */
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
        CategoryEntity(name = "House", type = CategoryType.EXPENSE, iconKey = "house", colorHex = 0xFF795548L, sortOrder = 4),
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
            "friend" in lower -> "friends"
            "book" in lower -> "books"
            "college" in lower || "school" in lower || "study" in lower -> "school"
            "tech" in lower || "laptop" in lower -> "tech"
            "trip" in lower || "travel" in lower -> "trip"
            "gift" in lower -> "gifts"
            "house" in lower || "rent" in lower || "home" in lower || "furniture" in lower -> "house"
            "sport" in lower || "gym" in lower || "football" in lower || "fitness" in lower -> "sports"
            "health" in lower || "med" in lower -> "health"
            "entertain" in lower || "movie" in lower -> "entertainment"
            "toilet" in lower || "soap" in lower -> "toiletry"
            "bill" in lower -> "bills"
            "cloth" in lower || "shop" in lower -> "clothes"
            "phone" in lower || "comm" in lower -> "phone"
            "pet" in lower -> "pets"
            "salary" in lower || "allowance" in lower || "tip" in lower -> "work"
            "saving" in lower -> "savings"
            type == CategoryType.INCOME -> "receive"
            else -> "star"
        }
    }
}
