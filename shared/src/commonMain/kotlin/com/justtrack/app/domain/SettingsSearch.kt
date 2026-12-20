package com.justtrack.app.domain

/**
 * Offline settings search that matches by meaning, not only by exact words: "dark", "night" and
 * "black" all find Light or dark; "fingerprint" finds App lock; "excel" finds CSV export.
 *
 * Each entry lists its own words; [SYNONYMS] links everyday words to them. Matching also accepts
 * prefixes ("curr") and one-letter typos ("currncy"). [pageKey] is a SettingsPage enum name.
 */
object SettingsSearch {

    data class Entry(val title: String, val pageKey: String, val section: String, val keywords: List<String>)

    data class Result(val entry: Entry, val score: Double)

    val ENTRIES: List<Entry> = listOf(
        Entry("Light or dark", "APPEARANCE", "Appearance", listOf("dark", "light", "mode", "appearance", "system")),
        Entry("Colour theme", "APPEARANCE", "Appearance", listOf("theme", "colour", "palette", "accent", "look")),
        Entry("App icon", "APPEARANCE", "Appearance", listOf("icon", "logo", "launcher", "homescreen", "classic", "paper", "chart", "bars", "beta", "appearance", "mark", "badge", "symbol")),
        Entry("Layout", "HOME", "Home screen", listOf("layout", "home", "style", "chart", "donut")),
        Entry("Background", "HOME", "Home screen", listOf("background", "backdrop", "wallpaper", "animate", "strength")),
        Entry("Icons around the chart", "HOME", "Home screen", listOf("icons", "chart", "donut", "ring", "percentages")),
        Entry("Budget rings", "HOME", "Home screen", listOf("budget", "ring", "category", "limit", "progress")),
        Entry("Category strip", "HOME", "Home screen", listOf("category", "strip", "pills", "chips")),
        Entry("Helpful hints", "HOME", "Home screen", listOf("hints", "tips", "reset", "tutorial", "onboarding", "payback", "refund", "transfer")),
        Entry("Show month strip", "HOME", "Home screen", listOf("month", "summary", "forecast", "pace", "strip", "insights")),
        Entry("Weeks start on", "HOME", "Home screen", listOf("week", "start", "sunday", "monday", "calendar")),
        Entry("List groups by day", "HOME", "Home screen", listOf("list", "group", "day", "ledger", "transactions")),
        Entry("Keypad layout", "LOGGING", "Logging & feel", listOf("keypad", "calculator", "numpad", "numbers", "layout")),
        Entry("Suggest category from note", "LOGGING", "Logging & feel", listOf("suggest", "category", "note", "auto", "smart")),
        Entry("Animations", "LOGGING", "Logging & feel", listOf("animations", "motion", "speed", "instant")),
        Entry("Apps on expenses", "LOGGING", "Adding expenses", listOf("apps", "swiggy", "zomato", "zepto", "blinkit", "amazon", "uber", "ordered online", "add app", "custom app", "shop")),
        Entry("Vibration feedback", "LOGGING", "Logging & feel", listOf("vibration", "haptic", "feedback", "buzz")),
        Entry("Currency", "MONEY", "Budget & money", listOf("currency", "symbol", "money")),
        Entry("Monthly budget", "MONEY", "Budget & money", listOf("budget", "monthly", "limit", "spending")),
        Entry("Leave rent and EMIs out", "MONEY", "Budget & money", listOf("rent", "emi", "exclude", "fixed", "budget")),
        Entry("Cost in hours of work", "MONEY", "Budget & money", listOf("hours", "work", "income", "salary", "cost")),
        Entry("App lock", "REMINDERS", "Reminders & lock", listOf("lock", "fingerprint", "biometric", "security", "pin", "password", "code")),
        Entry("Daily reminder", "REMINDERS", "Reminders & lock", listOf("reminder", "daily", "notification", "time")),
        Entry("Renewal alerts", "REMINDERS", "Reminders & lock", listOf("bills", "renewal", "alerts", "notification", "subscription", "due")),
        Entry("In the evening", "REMINDERS", "Reminders & lock", listOf("notification", "quiet", "days", "budget", "trip", "month", "summary", "nudge")),
        Entry("Payment requests", "FEATURES", "Features", listOf("upi", "qr", "whatsapp", "pay", "friends", "request")),
        Entry("Multiple accounts", "FEATURES", "Features", listOf("accounts", "wallets", "transfer", "bank", "multiple")),
        Entry("Subscriptions & bills", "FEATURES", "Features", listOf("subscriptions", "bills", "recurring", "renewal", "trial", "refund")),
        Entry("NFC", "FEATURES", "Features", listOf("nfc", "tap", "contactless", "card")),
        Entry("Friends' shares on credit cards", "FEATURES", "Features", listOf("credit", "card", "friends", "shares", "split", "bill", "repay")),
        Entry("Hide what you don't use", "FEATURES", "Features", listOf("hide", "show", "menu", "trips", "wishlist", "chats", "investments", "settle", "turn", "off", "metro", "card", "coupon", "places", "lists", "watchlist", "tickets", "side", "income", "scan", "bill", "returns", "beta")),
        Entry("Categories", "CATEGORIES", "Categories", listOf("categories", "order", "icon", "colour", "archive", "rename", "add")),
        Entry("Widgets", "WIDGET", "Widgets", listOf("widget", "homescreen", "launcher", "style")),
        Entry("Backup & restore", "DATA", "Backup & import", listOf("backup", "restore", "save", "file")),
        Entry("Lock auto-backups", "DATA", "Backup & import", listOf("auto", "backup", "password", "encrypt", "lock", "protect")),
        Entry("Import & export CSV", "DATA", "Backup & import", listOf("csv", "import", "export", "data")),
        Entry("Accounts and balances", "DATA", "Backup & import", listOf("accounts", "balance", "wallet")),
        Entry("Guide & help", "HELP", "Help & about", listOf("guide", "manual", "docs", "learn", "help", "about")),
        Entry("Report a bug", "HELP", "Help & about", listOf("bug", "report", "crash", "issue", "feedback", "github", "logs")),
        Entry("Check for updates", "HELP", "Help & about", listOf("update", "version", "release", "new", "about")),
    )

    /** Everyday words mapped to the words entries use. */
    private val SYNONYMS: Map<String, List<String>> = mapOf(
        "night" to listOf("dark"), "black" to listOf("dark"), "amoled" to listOf("dark"), "day" to listOf("light"),
        "white" to listOf("light"), "bright" to listOf("light"),
        "color" to listOf("colour"), "colors" to listOf("colour"), "colours" to listOf("colour"),
        "themes" to listOf("theme"), "skin" to listOf("theme"), "look" to listOf("theme", "appearance"),
        "rupee" to listOf("currency"), "rupees" to listOf("currency"), "inr" to listOf("currency"),
        "dollar" to listOf("currency"), "usd" to listOf("currency"), "euro" to listOf("currency"),
        "cap" to listOf("budget", "limit"), "allowance" to listOf("budget"), "spend" to listOf("spending", "budget"),
        "security" to listOf("lock"), "privacy" to listOf("lock"), "password" to listOf("lock"),
        "passcode" to listOf("lock"), "face" to listOf("biometric"), "unlock" to listOf("lock"),
        "secure" to listOf("lock"), "protect" to listOf("lock"),
        "notify" to listOf("notification"), "notifications" to listOf("notification"), "alarm" to listOf("reminder"),
        "remind" to listOf("reminder"), "reminders" to listOf("reminder"), "alert" to listOf("alerts"),
        "excel" to listOf("csv", "export"), "spreadsheet" to listOf("csv", "export"), "sheets" to listOf("csv"),
        "download" to listOf("export", "backup"), "copy" to listOf("backup"), "move" to listOf("backup", "restore"),
        "phone" to listOf("backup", "restore"), "transfer" to listOf("transfer", "backup"),
        "recover" to listOf("restore"), "load" to listOf("restore", "import"), "upload" to listOf("import"),
        "calc" to listOf("calculator"), "keyboard" to listOf("keypad"), "digits" to listOf("numbers"),
        "vibrate" to listOf("vibration"), "haptics" to listOf("haptic"), "shake" to listOf("vibration"),
        "fast" to listOf("animations", "instant"), "slow" to listOf("animations"), "smooth" to listOf("animations"),
        "lag" to listOf("animations"), "laggy" to listOf("animations"),
        "netflix" to listOf("subscriptions"), "rent" to listOf("rent", "bills"), "emis" to listOf("emi"),
        "loan" to listOf("emi"), "recurring" to listOf("recurring"),
        "wallet" to listOf("wallets", "accounts"), "card" to listOf("accounts"), "cash" to listOf("accounts"),
        "sunday" to listOf("sunday"), "monday" to listOf("monday"), "weekly" to listOf("week"),
        "monthly" to listOf("month"), "summary" to listOf("summary"), "prediction" to listOf("forecast"),
        "predict" to listOf("forecast"), "estimate" to listOf("forecast"),
        "problem" to listOf("bug"), "error" to listOf("bug", "crash"), "broken" to listOf("bug"),
        "help" to listOf("bug", "about"), "contact" to listOf("feedback"), "support" to listOf("bug", "feedback"),
        "upgrade" to listOf("update"), "latest" to listOf("update"), "updates" to listOf("update"),
        "salary" to listOf("salary", "income"), "earn" to listOf("income"), "wage" to listOf("work"),
        "home" to listOf("home", "homescreen"), "launcher" to listOf("widget", "icon"), "widgets" to listOf("widget"),
        "logo" to listOf("icon", "logo"), "logos" to listOf("icon", "logo"), "icon" to listOf("icon", "logo"),
        "icons" to listOf("icon", "icons"), "branding" to listOf("logo", "icon"), "symbol" to listOf("icon", "logo"),
        "badge" to listOf("icon", "logo"), "tip" to listOf("hints"), "tips" to listOf("hints"),
        "encrypt" to listOf("encrypt", "password"), "encrypted" to listOf("encrypt", "password"),
        "manual" to listOf("guide"), "docs" to listOf("guide"),
        "tags" to listOf("categories"), "category" to listOf("categories", "category"),
        "wallpaper" to listOf("background"),
    )

    fun search(query: String, entries: List<Entry> = ENTRIES, limit: Int = 8): List<Result> {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return emptyList()
        return entries.mapNotNull { entry ->
            val words = (entry.keywords + tokenize(entry.title)).distinct()
            var total = 0.0
            var matched = 0
            for (token in tokens) {
                val best = tokenScore(token, words)
                if (best > 0.0) matched++
                total += best
            }
            // Every word of a multi-word query should count for something; one stray word is tolerated.
            val needed = if (tokens.size <= 2) 1 else tokens.size - 1
            if (matched < needed || total <= 0.0) null else Result(entry, total)
        }
            .sortedWith(compareByDescending<Result> { it.score }.thenBy { it.entry.title })
            .take(limit)
    }

    private fun tokenScore(token: String, words: List<String>): Double {
        var best = directScore(token, words)
        SYNONYMS[token]?.forEach { syn -> best = maxOf(best, directScore(syn, words) * 0.9) }
        return best
    }

    private fun directScore(token: String, words: List<String>): Double {
        var best = 0.0
        for (word in words) {
            val score = when {
                word == token -> 3.0
                token.length >= 2 && word.startsWith(token) -> 2.0
                token.length >= 4 && word.length >= 4 && token.startsWith(word) -> 1.6
                token.length >= 4 && withinOneEdit(token, word) -> 1.5
                else -> 0.0
            }
            if (score > best) best = score
        }
        return best
    }

    internal fun tokenize(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && it !in STOP_WORDS }

    private val STOP_WORDS = setOf("the", "to", "of", "on", "in", "my", "and", "or", "how", "do", "an", "is", "it", "app", "change", "set", "turn", "off", "want", "make", "can", "for", "from", "show")

    internal fun withinOneEdit(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0
        var j = 0
        var edits = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                i++; j++
                continue
            }
            if (++edits > 1) return false
            when {
                a.length > b.length -> i++
                a.length < b.length -> j++
                else -> { i++; j++ }
            }
        }
        edits += (a.length - i) + (b.length - j)
        return edits <= 1
    }
}
