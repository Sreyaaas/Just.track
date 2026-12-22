package com.justtrack.app.domain

import kotlin.math.ln

/**
 * Offline settings search that matches by meaning, not only by exact words: "dark", "night" and
 * "black" all find Light or dark; "fingerprint" finds App lock; "excel" finds CSV export.
 *
 * Each entry lists its own words; [SYNONYMS] links everyday words to them. Matching also accepts
 * prefixes ("curr"), other forms ("reminding"), two halves typed the wrong way round and small typos.
 * Words that few settings share count for more than ones many do.
 */
object SettingsSearch {

    /** [pageKey] is a SettingsPage name. [target] is the words shown on that page, so it can scroll there and light it up. [phrases] match as a whole. */
    data class Entry(
        val title: String, val pageKey: String, val section: String, val keywords: List<String>,
        val target: String = title, val phrases: List<String> = emptyList(),
    )

    data class Result(val entry: Entry, val score: Double)

    private fun words(text: String) = text.split(' ')

    val ENTRIES: List<Entry> = listOf(
        Entry("Light or dark", "HOME", "Home screen", words("dark light mode appearance system"), "Mode"),
        Entry("Colour theme", "HOME", "Home screen", words("theme colour palette accent look"), "Colours"),
        Entry("App icon", "HOME", "Home screen", words("icon logo launcher homescreen classic paper chart bars appearance mark badge symbol"), phrases = listOf("chart icon", "launcher icon", "home screen icon")),
        Entry("Layout", "HOME", "Home screen", words("layout home style chart donut pie design")),
        Entry("Background", "HOME", "Home screen", words("background backdrop wallpaper pattern strength intensity lava lamp funky")),
        Entry("Animate background", "HOME", "Home screen", words("animate background motion moving backdrop"), "Background"),
        Entry("Icons around the chart", "HOME", "Home screen", words("icons chart donut ring number how many")),
        Entry("Show percentages", "HOME", "Home screen", words("percentages percent share chart")),
        Entry("Budget rings", "HOME", "Home screen", words("budget ring category limit progress")),
        Entry("Category strip", "HOME", "Home screen", words("category strip pills chips")),
        Entry("Side menu order", "HOME", "Home screen", words("side menu drawer order sidebar reorder arrange sort rearrange trackers")),
        Entry("Apps on expenses", "HOME", "Home screen", words("apps swiggy zomato zepto blinkit amazon uber ola online shop custom where bought")),
        Entry("Helpful hints", "HOME", "Home screen", words("hints tips reset tutorial onboarding payback refund transfer suggestion")),
        Entry("Show month strip", "HOME", "Home screen", words("month summary forecast pace strip insights")),
        Entry("Budget liquid", "HOME", "Home screen", words("liquid water fill budget chart tilt slosh pet left")),
        Entry("Weeks start on", "HOME", "Home screen", words("week start sunday monday calendar first")),
        Entry("List groups by day", "HOME", "Home screen", words("list group day ledger transactions sort date")),
        Entry("Keypad layout", "LOGGING", "Keypad & vibration", words("keypad calculator numpad numbers layout dialler"), "Keypad"),
        Entry("Suggest category from note", "LOGGING", "Keypad & vibration", words("suggest category note auto smart guess pick automatic")),
        Entry("Animations", "LOGGING", "Keypad & vibration", words("animations motion speed instant transition effects battery")),
        Entry("Vibration feedback", "LOGGING", "Keypad & vibration", words("vibration haptic feedback buzz touch")),
        Entry("Currency", "MONEY", "Budget & money", words("currency symbol money")),
        Entry("Monthly budget", "MONEY", "Budget & money", words("budget monthly limit spending")),
        Entry("Leave rent and EMIs out", "MONEY", "Budget & money", words("rent emi exclude fixed budget average outliers ignore")),
        Entry("How friends pay you", "MONEY", "Budget & money", words("upi id vpa address paid friends bank account qr paypal add another main")),
        Entry("Cost in hours of work", "MONEY", "Budget & money", words("hours work income salary cost worth")),
        Entry("App lock", "REMINDERS", "Reminders & lock", words("lock fingerprint biometric security pin password pattern code")),
        // Quiet on purpose: only its own names find it, never "show" or "mode" alone.
        Entry("Show mode", "REMINDERS", "Reminders & lock", listOf("demo", "sample", "fake", "dummy"), phrases = listOf("show mode", "demo mode", "sample data", "fake data")),
        Entry("Daily reminder", "REMINDERS", "Reminders & lock", words("reminder daily notification time log")),
        Entry("Renewal alerts", "REMINDERS", "Reminders & lock", words("bills renewal alerts notification subscription due"), "Bills"),
        Entry("Ticket reminders", "REMINDERS", "Reminders & lock", words("ticket train flight bus reminder notification leave travel journey"), "Tickets"),
        Entry("Metro line direction", "REMINDERS", "Reminders & lock", words("metro line station direction end top route turn"), "Metro"),
        Entry("Quiet days", "REMINDERS", "Reminders & lock", words("quiet days forgot nothing logged nudge notification catch evening")),
        Entry("Budget running out", "REMINDERS", "Reminders & lock", words("budget running out warning overspend notification alert evening")),
        Entry("Last month's summary", "REMINDERS", "Reminders & lock", words("month summary notification recap evening"), "Last month"),
        Entry("Trip notifications", "REMINDERS", "Reminders & lock", words("trip packing notification evening after travel"), "On a trip"),
        Entry("Card and coupon alerts", "REMINDERS", "Reminders & lock", words("card low balance fastag metro coupon expiry ending notification credit due alerts"), "Cards running low"),
        Entry("Payment requests", "FEATURES", "Features", words("upi qr whatsapp pay friends request paypal venmo")),
        Entry("Multiple accounts", "FEATURES", "Features", words("accounts wallets transfer bank multiple")),
        Entry("NFC", "FEATURES", "Features", words("nfc tap contactless card"), "Extras"),
        Entry("Friends' shares on credit cards", "FEATURES", "Features", words("credit card friends shares split bill repay"), "Show friends' shares on credit cards"),
        Entry("Hide what you don't use", "FEATURES", "Features", words("hide show menu trips wishlist chats investments settle turn off metro card coupon places lists watchlist tickets side income scan bill returns beta feature disable enable remove"), "In the menu"),
        Entry("Categories", "CATEGORIES", "Categories", words("categories order icon colour archive rename add delete new edit")),
        Entry("Widgets", "WIDGET", "Widgets", words("widget homescreen launcher style"), "Look"),
        Entry("Hide amounts on widgets", "WIDGET", "Widgets", words("hide amounts widget private stars mask"), "Hide amounts"),
        Entry("Backup & restore", "DATA", "Backup & import", words("backup restore save file json"), "Your backups"),
        Entry("Weekly auto-backup", "DATA", "Backup & import", words("auto automatic weekly backup schedule downloads folder"), "Weekly auto-backup"),
        Entry("Lock auto-backups", "DATA", "Backup & import", words("auto backup password encrypt lock protect"), "Lock auto-backups with a password"),
        Entry("Import & export CSV", "DATA", "Backup & import", words("csv import export data"), "Your backups"),
        Entry("Move from another app", "DATA", "Backup & import", words("import migrate move switch another monefy money manager realbyte wallet history old app"), "Move from another app"),
        Entry("Accounts and balances", "DATA", "Backup & import", words("accounts balance wallet bank cash"), "Accounts"),
        Entry("Guide & help", "HELP", "Help & about", words("guide manual docs learn help about how"), "Learn the app"),
        Entry("Report a bug", "HELP", "Help & about", words("bug report crash issue feedback github logs"), "Something not working?"),
        Entry("Check for updates", "HELP", "Help & about", words("update version release new about"), "About"),
    )

    /** Everyday words mapped to the words entries use. */
    private val SYNONYMS: Map<String, List<String>> = buildMap {
        fun link(vararg to: String, from: String) = from.split(' ').forEach { word -> put(word, getOrElse(word) { emptyList() } + to) }
        link("dark", from = "night black amoled oled dim midnight")
        link("light", from = "day white bright")
        link("mode", from = "eyes")
        link("colour", from = "color colors colours colourful purple blue green red pink orange")
        link("theme", from = "themes skin look colour color appearance design")
        link("appearance", from = "look")
        link("currency", from = "rupee rupees inr dollar dollars usd euro euros eur pound pounds gbp forex")
        link("budget", from = "cap allowance spend overspending overspend saving savings goal target")
        link("limit", from = "cap maximum max")
        link("lock", from = "security secure privacy private password passcode passkey unlock protect safe hide")
        link("biometric", from = "face faceid touchid thumb finger")
        link("notification", from = "notify notifications ping popup alert remind")
        link("reminder", from = "alarm remind reminders nag nudge")
        link("alerts", from = "alert warn warning warnings")
        link("csv", "export", from = "excel spreadsheet sheets sheet xls xlsx table")
        link("backup", from = "download copy move phone transfer cloud drive sync recover lost json")
        link("restore", from = "move phone recover load lost undo reinstall sync")
        link("export", from = "download share extract")
        link("import", from = "upload load bring migrate migration switch")
        link("calculator", from = "calc")
        link("keypad", from = "keyboard typing type input buttons")
        link("numbers", from = "digits")
        link("vibration", "haptic", from = "vibrate vibrating haptics shake sound buzzing")
        link("animations", from = "fast faster slow slower smooth lag laggy motion animated battery")
        link("subscription", "bills", from = "netflix spotify subscriptions recurring autopay renewals renew")
        link("rent", from = "house")
        link("emi", from = "emis loan loans instalment installment mortgage")
        link("accounts", from = "wallet card cash bank upi savings hdfc sbi icici")
        link("week", from = "weekly")
        link("month", from = "monthly recap")
        link("forecast", from = "prediction predict estimate projection")
        link("bug", from = "problem error broken wrong stuck freeze crashing crashed help support contact fix")
        link("feedback", from = "contact support suggest suggestion email rate review")
        link("update", from = "upgrade latest updates newer")
        link("income", from = "earn earning earnings salary paycheck wage wages")
        link("work", from = "wage job")
        link("homescreen", "home", from = "launcher front main dashboard")
        link("widget", from = "launcher widgets")
        link("icon", "logo", from = "logos branding symbol badge")
        link("icons", from = "icon")
        link("hints", from = "tip tips popups advice")
        link("encrypt", "password", from = "encrypted encryption secret")
        link("guide", from = "manual docs tutorial instructions faq learn use")
        link("categories", from = "tags tag category folders")
        link("category", from = "tag label")
        link("background", from = "wallpaper backdrop image picture")
        link("menu", from = "drawer sidebar hamburger navigation")
        link("order", from = "reorder rearrange arrange sort")
        link("train", "flight", "ticket", from = "irctc journey boarding pnr bus")
        link("friends", from = "friend roommate people split")
        link("upi", from = "gpay phonepe paytm qr bhim")
        link("percentages", from = "percent percentage %")
        link("chart", from = "graph pie donut circle")
        link("amounts", from = "balance amount money numbers")
        link("sample", from = "pretend testing")
    }

    private data class Known(val entry: Entry, val title: List<String>, val all: List<String>)

    fun search(query: String, entries: List<Entry> = ENTRIES, limit: Int = 8): List<Result> {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return emptyList()
        val typed = plain(query)
        val known = entries.map { e -> val t = tokenize(e.title); Known(e, t, (e.keywords.map { it.lowercase() } + t).distinct()) }
        // A word half the settings share says little; one only a single setting has says it all.
        val weights = tokens.associateWith { token ->
            val shared = known.count { tokenScore(token, it.all) >= 2.0 }
            1.0 + 0.35 * ln((known.size + 1.0) / (shared + 1.0))
        }
        val found = known.mapNotNull { k ->
            var total = 0.0
            var matched = 0
            for (token in tokens) {
                var best = tokenScore(token, k.all)
                if (best > 0.0) { matched++; if (directScore(token, k.title) >= 2.0) best += 0.7 }
                total += best * weights.getValue(token)
            }
            val title = plain(k.entry.title)
            val whole = when {
                typed == title || typed in k.entry.phrases -> 8.0
                k.entry.phrases.any { it in typed } -> 6.0
                typed.length >= 3 && title.startsWith(typed) -> 3.0
                typed.length >= 4 && typed in title -> 1.5
                else -> 0.0
            }
            // Half the words is enough: people type whole sentences, with words no setting has.
            if (whole == 0.0 && matched * 2 < tokens.size) return@mapNotNull null
            if (whole == 0.0 && total <= 0.0) return@mapNotNull null
            Result(k.entry, total * matched.coerceAtLeast(1) / tokens.size + whole)
        }.sortedWith(compareByDescending<Result> { it.score }.thenBy { it.entry.title })
        // Far weaker matches only push the right one out of sight.
        val enough = (found.firstOrNull()?.score ?: 0.0) * 0.3
        return found.filter { it.score >= enough }.take(limit)
    }

    private fun tokenScore(token: String, words: List<String>): Double {
        var best = directScore(token, words)
        val meant = SYNONYMS[token] ?: SYNONYMS[stem(token)]
        if (meant != null) meant.forEach { best = maxOf(best, directScore(it, words) * 0.9) }
        else if (best < 2.0 && token.length >= 4) {
            // Half-typed or misspelt everyday words count too: "fingr", "spreadsh".
            SYNONYMS.forEach { (word, to) ->
                if (word.length >= 4 && (word.startsWith(token) || (token.length >= 5 && withinOneEdit(token, word)))) to.forEach { best = maxOf(best, directScore(it, words) * 0.6) }
            }
        }
        return best
    }

    private fun directScore(token: String, words: List<String>): Double {
        var best = 0.0
        for (word in words) {
            val score = when {
                word == token -> 3.0
                stem(word) == stem(token) -> 2.7
                token.length >= 2 && word.startsWith(token) -> 2.0
                token.length >= 4 && word.length >= 4 && token.startsWith(word) -> 1.6
                token.length >= 4 && withinOneEdit(token, word) -> 1.5
                token.length >= 4 && word.length >= 6 && token in word -> 1.2
                token.length >= 7 && word.length >= 7 && edits(token, word) <= 2 -> 1.1
                // Still being typed, with a slip in it: "notfic" for notification.
                token.length >= 5 && word.length > token.length && withinOneEdit(token, word.take(token.length)) -> 1.0
                else -> 0.0
            }
            if (score > best) best = score
        }
        return best
    }

    /** "reminders", "reminding" and "remind" are one word. Light on purpose: short words are left alone. */
    private fun stem(word: String): String = when {
        word.length > 6 && word.endsWith("ing") -> word.dropLast(3)
        word.length > 5 && word.endsWith("ies") -> word.dropLast(3) + "y"
        word.length > 5 && word.endsWith("ed") -> word.dropLast(2)
        word.length > 3 && word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
        else -> word
    }

    private fun plain(text: String) = split(text).joinToString(" ")

    private fun split(text: String) = text.lowercase().replace("'", "").replace("\u2019", "").split(Regex("[^\\p{L}\\p{N}%]+")).filter { it.isNotEmpty() }

    /** The words that matter. When only filler is typed ("turn off"), the filler is all there is to go by. */
    fun tokenize(text: String): List<String> {
        val all = split(text).filter { it.length >= 2 || it == "%" }
        return all.filter { it !in STOP_WORDS }.ifEmpty { all }.distinct()
    }

    private val STOP_WORDS = words(
        "the to of on in my and or how do an is it its app change set turn off want make can for from show me this that with when where what why which " +
            "are be am does did dont doesnt cant not no please setting settings option options switch enable disable get got have has need using at by into there some any up you your if so too very",
    ).toSet()

    internal fun withinOneEdit(a: String, b: String): Boolean = kotlin.math.abs(a.length - b.length) <= 1 && edits(a, b) <= 1

    /** How many slips apart two words are; two letters swapped is one slip. */
    private fun edits(a: String, b: String): Int {
        if (kotlin.math.abs(a.length - b.length) > 2) return 9
        var before = IntArray(0)
        var last = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val row = IntArray(b.length + 1)
            row[0] = i
            for (j in 1..b.length) {
                row[j] = minOf(last[j] + 1, row[j - 1] + 1, last[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) row[j] = minOf(row[j], before[j - 2] + 1)
            }
            before = last
            last = row
        }
        return last[b.length]
    }
}
