package com.justtrack.app.data.local

import com.justtrack.app.onThisBuild

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeStyle(val displayName: String, val subtitle: String) {
    MATERIAL_YOU("Material You", "Dynamic wallpaper colors (Android 12+)"),
    JUST_TRACK_CORE("just.track Core", "Crisp emerald, coral & clean canvas"),
    AMOLED_BLACK("AMOLED Black", "Pure pitch-black for OLED screens"),
    MIDNIGHT_INDIGO("Midnight Indigo", "Deep slate & electric violet-blue"),
    FOREST_MINT("Forest Mint", "Calm sage & botanical green"),
    SUNSET_AMBER("Sunset Amber", "Warm terracotta & golden amber"),
    OCEAN_TEAL("Ocean Teal", "Fresh aqua & deep sea slate"),
    ROSE_QUARTZ("Rose Quartz", "Soft blush rose & berry plum"),
    CYBER_LAVENDER("Cyber Lavender", "Electric violet & deep iris"),
    WARM_ESPRESSO("Warm Espresso", "Rich mocha & toasted cream"),
    NORDIC_FROST("Nordic Frost", "Crisp sky-ice & cool slate"),
    GOLD_OBSIDIAN("Gold & Obsidian", "Champagne gold & dark obsidian"),
    CHERRY_BLOSSOM("Cherry Blossom", "Soft pink with deep cherry"),
    GRAPHITE_MONO("Graphite", "Neutral greys with one blue accent"),
    TROPICAL_LIME("Tropical Lime", "Bright lime with deep teal"),
    ROYAL_PLUM("Royal Plum", "Plum purple with gold"),
}

enum class ThemeAppearanceMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class WidgetStyle(val displayName: String, val subtitle: String) {
    CLASSIC("Classic Card", "Surface card with totals, +/- & shortcuts"),
    TINTED("Material Tinted", "Primary-accented Material You card"),
    DARK_AMOLED("AMOLED Dark", "Pitch-dark card with high-contrast buttons"),
    MINIMAL_GLASS("Translucent", "Clean tinted minimal card"),
    COMPACT("Compact Bar", "Slim balance/spent bar + +/- buttons"),
}

enum class WidgetDisplayMetric(val label: String) {
    SPENT_AND_RECEIVED("Spent & Received"),
    SPENT_ONLY("Spent Only"),
    NET_BALANCE("Net Balance"),
    DAILY_PACE("Daily Pace & Budget"),
}

enum class MainLayoutStyle(val displayName: String, val subtitle: String) {
    DONUT_RING("Classic Ring", "Radial donut chart with icon ring"),
    PIE_PLUS_RECENT("Pie + Recent", "Compact donut chart with recent list below"),
    CATEGORY_BARS("Category Bars", "Clean ranked bars + quick summary"),
    MINIMAL_CARDS("Minimal Cards", "Card overview + recent transactions"),
    DAILY_TIMELINE("Daily Timeline", "Day-by-day feed with quick category pills"),
}

enum class HomeBackdropStyle(val displayName: String, val subtitle: String) {
    PLAIN("Plain", "Clean background, no decoration"),
    AURORA("Aurora", "Soft drifting glow in your theme colors"),
    SPEND_GLOW("Spend Glow", "Your top categories' colours glow behind the chart"),
    ORBIT_RINGS("Orbit", "Night sky with lights circling the chart"),
    DOT_GRID("Dots", "Colour-shifting dots, brightest round the chart"),
    FUNKY("Your city", "Each category is a building that grows as you spend, and the sky follows the clock"),
    ;

    companion object {
        /** The ones this build offers. */
        val offered: List<HomeBackdropStyle> get() = entries.filter { it != FUNKY || com.justtrack.app.ComingLater.CITY }
    }
}

enum class BackdropIntensity(val label: String, val factor: Float) {
    SUBTLE("Subtle", 0.6f),
    BALANCED("Balanced", 1f),
    VIVID("Vivid", 1.5f),
}

/** A new install starts with just these; the rest are a tap away in Settings → Features. */
private val core: Set<Feature> = setOf(Feature.TRIPS, Feature.SETTLE_UP, Feature.CARDS, Feature.BILLS, Feature.TRENDS)
/** What a new install starts with switched off: everything but the core. */
// The personal build shows every section, new ones included, without turning each on.
// Beta sections start off on every build, until turned on.
internal val startingOff: Set<Feature> = (if (com.justtrack.app.Experiments.PERSONAL) emptySet() else Feature.entries.toSet() - core) +
    Feature.entries.filter { it.beta }
/** What started off before the core-only change, so people who had the app keep what they saw. */
private const val KEY_FEATURES_PICKED = "features_picked"

private val startedOffBefore: Set<Feature> = Feature.entries.filter { it.startsOff }.toSet()

data class UserPreferences(
    val themeStyle: AppThemeStyle = AppThemeStyle.JUST_TRACK_CORE,
    val appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.SYSTEM,
    val defaultCurrency: String = "INR",
    val widgetPeriod: String = "MONTH",
    val widgetStyle: WidgetStyle = WidgetStyle.CLASSIC,
    val widgetAccountId: Long? = null,
    val widgetDisplayMetric: WidgetDisplayMetric = WidgetDisplayMetric.SPENT_AND_RECEIVED,
    val widgetHideAmounts: Boolean = false,
    // Total Customizability & Animation Preferences
    val animationsEnabled: Boolean = true,
    val chartRingSlots: Int = 8,
    val showRingPercentages: Boolean = true,
    val showBottomCategoryStrip: Boolean = true,
    val smartNoteAutoCategory: Boolean = true,
    /** The interval last picked on Home, as [com.justtrack.app.domain.PeriodWindow.saved] writes it. */
    val defaultPeriod: String = "MONTH",
    val defaultLedgerByDay: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val monthlyBudgetMinor: Long = 0L,
    val activeTripTag: String? = null,
    val privacyBlurEnabled: Boolean = false,
    val mainLayoutStyle: MainLayoutStyle = MainLayoutStyle.DONUT_RING,
    val homeBackdropStyle: HomeBackdropStyle = HomeBackdropStyle.AURORA,
    val homeBackdropIntensity: BackdropIntensity = BackdropIntensity.BALANCED,
    val homeBackdropMotion: Boolean = true,
    val excludeOutliersFromDailyAvg: Boolean = true,
    val monthlyIncomeMinor: Long = 0L,
    val monthlyWorkHours: Int = 160,
    val autoBackupEnabled: Boolean = true,
    val lastAutoBackupEpochDay: Long = 0L,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 21,
    val reminderMinute: Int = 0,
    val reminderTimesCsv: String = "21:00",
    val multiAccountAndTransferEnabled: Boolean = false,
    val subscriptionsAndRecurringEnabled: Boolean = true,
    val hiddenFeatures: Set<Feature> = startingOff,
    val subscriptionRenewalAlertsEnabled: Boolean = true,
    /** Monthly budget per category, "categoryId:amountMinor,…" (see CategoryBudgetCodec). */
    val categoryBudgetsCsv: String = "",
    val weekStartsOnSunday: Boolean = false,
    /** Keypad with 7 8 9 on the top row, like a desk calculator (default is 1 2 3 on top, like a phone). */
    val keypadCalculatorLayout: Boolean = false,
    val showMonthStrip: Boolean = true,
    val showBudgetRings: Boolean = true,
    /** Apps not offered when adding an expense, as "GROUP:key" (like "FOOD:swish"). */
    val hiddenVia: Set<String> = emptySet(),
    /** Apps added by hand, as "GROUP|Name". */
    val customVia: Set<String> = emptySet(),
    /** Who paid back what on each credit card's sheet. Turns itself on with the first split on a card. */
    val showCardShares: Boolean = false,
    /** Hints in the entry sheet (pay back, refund, transfer). */
    val entryHints: Boolean = true,
    /** Hint kinds closed three times, no longer shown. */
    val mutedHints: Set<String> = emptySet(),
) {
    fun shows(feature: Feature): Boolean = feature.onThisBuild &&
        if (feature == Feature.BILLS) subscriptionsAndRecurringEnabled else feature !in hiddenFeatures

    /** The trip new spends go to, unless trips are hidden. */
    val currentTrip: String?
        get() = activeTripTag?.takeIf { shows(Feature.TRIPS) }

    val weekStart: java.time.DayOfWeek
        get() = if (weekStartsOnSunday) java.time.DayOfWeek.SUNDAY else java.time.DayOfWeek.MONDAY

    val categoryBudgets: Map<Long, Long>
        get() = com.justtrack.app.domain.CategoryBudgetCodec.decode(categoryBudgetsCsv)

    val reminderTimes: List<Pair<Int, Int>>
        get() = parseReminderTimes(reminderTimesCsv, reminderHour, reminderMinute)

    companion object {
        fun parseReminderTimes(csv: String?, fallbackHour: Int = 21, fallbackMinute: Int = 0): List<Pair<Int, Int>> {
            val parsed = csv.orEmpty()
                .split(",")
                .mapNotNull { token ->
                    val parts = token.trim().split(":")
                    if (parts.size != 2) return@mapNotNull null
                    val h = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return@mapNotNull null
                    val m = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return@mapNotNull null
                    h to m
                }
                .distinct()
                .sortedWith(compareBy<Pair<Int, Int>> { it.first }.thenBy { it.second })
            return parsed.ifEmpty { listOf(fallbackHour.coerceIn(0, 23) to fallbackMinute.coerceIn(0, 59)) }
        }

        fun encodeReminderTimes(times: List<Pair<Int, Int>>): String =
            times.distinct()
                .sortedWith(compareBy<Pair<Int, Int>> { it.first }.thenBy { it.second })
                .joinToString(",") { (h, m) -> "%02d:%02d".format(java.util.Locale.US, h.coerceIn(0, 23), m.coerceIn(0, 59)) }
    }
}

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("just_track_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<UserPreferences> = _state.asStateFlow()

    /** Reads everything again, after a restore wrote the settings underneath. */
    fun reload() { _state.value = load() }

    private fun load(): UserPreferences {
        if (!prefs.contains("core_defaults_v2")) {
            val existing = prefs.all.isNotEmpty()
            val edit = prefs.edit().putBoolean("core_defaults_v2", true)
            // Only a brand-new install is asked what it wants to track.
            if (existing || com.justtrack.app.Experiments.PERSONAL) edit.putBoolean(KEY_FEATURES_PICKED, true)
            // Someone already using the app: everything that used to be on stays on.
            if (existing || com.justtrack.app.Experiments.PERSONAL) {
                val keepOn = (startingOff - startedOffBefore - features(KEY_HIDDEN_FEATURES)) + features(KEY_TURNED_ON_FEATURES)
                edit.putStringSet(KEY_TURNED_ON_FEATURES, keepOn.map { it.name }.toSet())
            }
            edit.commit()
        }
        val styleName = prefs.getString(KEY_THEME_STYLE, AppThemeStyle.JUST_TRACK_CORE.name)
        val modeName = prefs.getString(KEY_APPEARANCE_MODE, ThemeAppearanceMode.SYSTEM.name)
        val currency = prefs.getString(KEY_CURRENCY, "INR") ?: "INR"
        val widgetPeriod = prefs.getString(KEY_WIDGET_PERIOD, "MONTH") ?: "MONTH"
        val widgetStyleName = prefs.getString(KEY_WIDGET_STYLE, WidgetStyle.CLASSIC.name)
        val widgetAccRaw = prefs.getLong(KEY_WIDGET_ACCOUNT_ID, -1L)
        val widgetMetricName = prefs.getString(
            KEY_WIDGET_METRIC,
            WidgetDisplayMetric.SPENT_AND_RECEIVED.name,
        )
        val hideAmounts = prefs.getBoolean(KEY_WIDGET_HIDE_AMOUNTS, false)

        return UserPreferences(
            themeStyle = AppThemeStyle.entries.firstOrNull { it.name == styleName }
                ?: AppThemeStyle.JUST_TRACK_CORE,
            appearanceMode = ThemeAppearanceMode.entries.firstOrNull { it.name == modeName }
                ?: ThemeAppearanceMode.SYSTEM,
            defaultCurrency = currency,
            widgetPeriod = widgetPeriod,
            widgetStyle = WidgetStyle.entries.firstOrNull { it.name == widgetStyleName }
                ?: WidgetStyle.CLASSIC,
            widgetAccountId = if (widgetAccRaw > 0L) widgetAccRaw else null,
            widgetDisplayMetric = WidgetDisplayMetric.entries.firstOrNull { it.name == widgetMetricName }
                ?: WidgetDisplayMetric.SPENT_AND_RECEIVED,
            widgetHideAmounts = hideAmounts,
            animationsEnabled = prefs.getBoolean(KEY_ANIMATIONS_ENABLED, true),
            chartRingSlots = prefs.getInt(KEY_CHART_RING_SLOTS, 8),
            showRingPercentages = prefs.getBoolean(KEY_SHOW_RING_PCT, true),
            showBottomCategoryStrip = prefs.getBoolean(KEY_SHOW_BOTTOM_STRIP, true),
            smartNoteAutoCategory = prefs.getBoolean(KEY_SMART_NOTE_AUTO_CAT, true),
            defaultPeriod = prefs.getString(KEY_DEFAULT_PERIOD, "MONTH") ?: "MONTH",
            defaultLedgerByDay = prefs.getBoolean(KEY_DEFAULT_LEDGER_BY_DAY, false),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, true),
            biometricLockEnabled = prefs.getBoolean(KEY_BIOMETRIC_LOCK, false),
            monthlyBudgetMinor = prefs.getLong(KEY_MONTHLY_BUDGET_MINOR, 0L),
            activeTripTag = prefs.getString(KEY_ACTIVE_TRIP_TAG, null)?.takeIf { it.isNotBlank() },
            privacyBlurEnabled = prefs.getBoolean(KEY_PRIVACY_BLUR, false),
            mainLayoutStyle = MainLayoutStyle.entries.firstOrNull {
                it.name == prefs.getString(KEY_MAIN_LAYOUT_STYLE, MainLayoutStyle.DONUT_RING.name)
            } ?: MainLayoutStyle.DONUT_RING,
            homeBackdropStyle = HomeBackdropStyle.offered.firstOrNull {
                it.name == prefs.getString(KEY_HOME_BACKDROP_STYLE, null) || (it == HomeBackdropStyle.FUNKY && prefs.getString(KEY_HOME_BACKDROP_STYLE, null) == "SOFT_WAVES")
            } ?: HomeBackdropStyle.AURORA,
            homeBackdropIntensity = BackdropIntensity.entries.firstOrNull {
                it.name == prefs.getString(KEY_HOME_BACKDROP_INTENSITY, null)
            } ?: BackdropIntensity.BALANCED,
            homeBackdropMotion = prefs.getBoolean(KEY_HOME_BACKDROP_MOTION, true),
            excludeOutliersFromDailyAvg = prefs.getBoolean(KEY_EXCLUDE_OUTLIERS_AVG, true),
            monthlyIncomeMinor = prefs.getLong(KEY_MONTHLY_INCOME_MINOR, 0L),
            monthlyWorkHours = prefs.getInt(KEY_MONTHLY_WORK_HOURS, 160).coerceIn(1, 744),
            autoBackupEnabled = prefs.getBoolean(KEY_AUTO_BACKUP_ENABLED, true),
            lastAutoBackupEpochDay = prefs.getLong(KEY_LAST_AUTO_BACKUP_DAY, 0L),
            reminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false),
            reminderHour = prefs.getInt(KEY_REMINDER_HOUR, 21).coerceIn(0, 23),
            reminderMinute = prefs.getInt(KEY_REMINDER_MINUTE, 0).coerceIn(0, 59),
            reminderTimesCsv = run {
                val h = prefs.getInt(KEY_REMINDER_HOUR, 21).coerceIn(0, 23)
                val m = prefs.getInt(KEY_REMINDER_MINUTE, 0).coerceIn(0, 59)
                val defaultCsv = "%02d:%02d".format(java.util.Locale.US, h, m)
                prefs.getString(KEY_REMINDER_TIMES_CSV, defaultCsv)?.takeIf { it.isNotBlank() } ?: defaultCsv
            },
            multiAccountAndTransferEnabled = prefs.getBoolean(KEY_MULTI_ACCOUNT_TRANSFER, false),
            subscriptionsAndRecurringEnabled = prefs.getBoolean(KEY_SUBSCRIPTIONS_RECURRING, true),
            hiddenFeatures = features(KEY_HIDDEN_FEATURES) + (startingOff - features(KEY_TURNED_ON_FEATURES)),
            subscriptionRenewalAlertsEnabled = prefs.getBoolean(KEY_SUBSCRIPTION_ALERTS, true),
            categoryBudgetsCsv = prefs.getString(KEY_CATEGORY_BUDGETS, "").orEmpty(),
            weekStartsOnSunday = prefs.getBoolean(KEY_WEEK_STARTS_SUNDAY, false),
            keypadCalculatorLayout = prefs.getBoolean(KEY_KEYPAD_CALCULATOR, false),
            showMonthStrip = prefs.getBoolean(KEY_SHOW_MONTH_STRIP, true),
            showBudgetRings = prefs.getBoolean(KEY_SHOW_BUDGET_RINGS, true),
            hiddenVia = prefs.getStringSet(KEY_HIDDEN_VIA, null).orEmpty().toSet(),
            customVia = prefs.getStringSet(KEY_CUSTOM_VIA, null).orEmpty().toSet(),
            showCardShares = prefs.getBoolean("show_card_shares", false),
            entryHints = prefs.getBoolean("entry_hints", true),
            mutedHints = HINT_KINDS.filter { prefs.getInt("hint_closed_$it", 0) >= 3 }.toSet(),
        )
    }

    fun setThemeStyle(style: AppThemeStyle) {
        prefs.edit().putString(KEY_THEME_STYLE, style.name).apply()
        _state.value = _state.value.copy(themeStyle = style)
    }

    fun setAppearanceMode(mode: ThemeAppearanceMode) {
        prefs.edit().putString(KEY_APPEARANCE_MODE, mode.name).apply()
        _state.value = _state.value.copy(appearanceMode = mode)
    }

    fun setDefaultCurrency(currency: String) {
        prefs.edit().putString(KEY_CURRENCY, currency.uppercase()).apply()
        _state.value = _state.value.copy(defaultCurrency = currency.uppercase())
    }

    fun setWidgetPeriod(period: String) {
        prefs.edit().putString(KEY_WIDGET_PERIOD, period).apply()
        _state.value = _state.value.copy(widgetPeriod = period)
    }

    fun setWidgetStyle(style: WidgetStyle) {
        prefs.edit().putString(KEY_WIDGET_STYLE, style.name).apply()
        _state.value = _state.value.copy(widgetStyle = style)
    }

    fun setWidgetAccountId(accountId: Long?) {
        prefs.edit().putLong(KEY_WIDGET_ACCOUNT_ID, accountId ?: -1L).apply()
        _state.value = _state.value.copy(widgetAccountId = accountId)
    }

    fun setWidgetDisplayMetric(metric: WidgetDisplayMetric) {
        prefs.edit().putString(KEY_WIDGET_METRIC, metric.name).apply()
        _state.value = _state.value.copy(widgetDisplayMetric = metric)
    }

    fun setWidgetHideAmounts(hide: Boolean) {
        prefs.edit().putBoolean(KEY_WIDGET_HIDE_AMOUNTS, hide).apply()
        _state.value = _state.value.copy(widgetHideAmounts = hide)
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ANIMATIONS_ENABLED, enabled).apply()
        _state.value = _state.value.copy(animationsEnabled = enabled)
    }

    fun setChartRingSlots(slots: Int) {
        prefs.edit().putInt(KEY_CHART_RING_SLOTS, slots).apply()
        _state.value = _state.value.copy(chartRingSlots = slots)
    }

    fun setShowRingPercentages(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_RING_PCT, show).apply()
        _state.value = _state.value.copy(showRingPercentages = show)
    }

    fun setShowBottomCategoryStrip(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_BOTTOM_STRIP, show).apply()
        _state.value = _state.value.copy(showBottomCategoryStrip = show)
    }

    fun setSmartNoteAutoCategory(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_NOTE_AUTO_CAT, enabled).apply()
        _state.value = _state.value.copy(smartNoteAutoCategory = enabled)
    }

    fun setDefaultPeriod(period: String) {
        prefs.edit().putString(KEY_DEFAULT_PERIOD, period).apply()
        _state.value = _state.value.copy(defaultPeriod = period)
    }

    fun setDefaultLedgerByDay(byDay: Boolean) {
        prefs.edit().putBoolean(KEY_DEFAULT_LEDGER_BY_DAY, byDay).apply()
        _state.value = _state.value.copy(defaultLedgerByDay = byDay)
    }

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
        _state.value = _state.value.copy(hapticsEnabled = enabled)
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, enabled).apply()
        _state.value = _state.value.copy(biometricLockEnabled = enabled)
    }

    fun setMonthlyBudgetMinor(amountMinor: Long) {
        prefs.edit().putLong(KEY_MONTHLY_BUDGET_MINOR, amountMinor.coerceAtLeast(0L)).apply()
        _state.value = _state.value.copy(monthlyBudgetMinor = amountMinor.coerceAtLeast(0L))
    }

    fun setActiveTripTag(tag: String?) {
        val cleaned = tag?.trim()?.takeIf { it.isNotEmpty() }
        prefs.edit().putString(KEY_ACTIVE_TRIP_TAG, cleaned).apply()
        _state.value = _state.value.copy(activeTripTag = cleaned)
    }

    fun setPrivacyBlurEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PRIVACY_BLUR, enabled).apply()
        _state.value = _state.value.copy(privacyBlurEnabled = enabled)
    }

    fun setHomeBackdropStyle(style: HomeBackdropStyle) {
        prefs.edit().putString(KEY_HOME_BACKDROP_STYLE, style.name).apply()
        _state.value = _state.value.copy(homeBackdropStyle = style)
    }

    fun setHomeBackdropIntensity(intensity: BackdropIntensity) {
        prefs.edit().putString(KEY_HOME_BACKDROP_INTENSITY, intensity.name).apply()
        _state.value = _state.value.copy(homeBackdropIntensity = intensity)
    }

    fun setHomeBackdropMotion(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HOME_BACKDROP_MOTION, enabled).apply()
        _state.value = _state.value.copy(homeBackdropMotion = enabled)
    }

    fun setMainLayoutStyle(style: MainLayoutStyle) {
        prefs.edit().putString(KEY_MAIN_LAYOUT_STYLE, style.name).apply()
        _state.value = _state.value.copy(mainLayoutStyle = style)
    }

    fun setExcludeOutliersFromDailyAvg(exclude: Boolean) {
        prefs.edit().putBoolean(KEY_EXCLUDE_OUTLIERS_AVG, exclude).apply()
        _state.value = _state.value.copy(excludeOutliersFromDailyAvg = exclude)
    }

    fun setMonthlyIncomeMinor(amountMinor: Long) {
        val safe = amountMinor.coerceAtLeast(0L)
        prefs.edit().putLong(KEY_MONTHLY_INCOME_MINOR, safe).apply()
        _state.value = _state.value.copy(monthlyIncomeMinor = safe)
    }

    fun setMonthlyWorkHours(hours: Int) {
        val safe = hours.coerceIn(1, 744)
        prefs.edit().putInt(KEY_MONTHLY_WORK_HOURS, safe).apply()
        _state.value = _state.value.copy(monthlyWorkHours = safe)
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_BACKUP_ENABLED, enabled).apply()
        _state.value = _state.value.copy(autoBackupEnabled = enabled)
    }

    fun setLastAutoBackupEpochDay(epochDay: Long) {
        prefs.edit().putLong(KEY_LAST_AUTO_BACKUP_DAY, epochDay).apply()
        _state.value = _state.value.copy(lastAutoBackupEpochDay = epochDay)
    }

    fun setReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDER_ENABLED, enabled).apply()
        _state.value = _state.value.copy(reminderEnabled = enabled)
    }

    fun setReminderTime(hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val updated = (_state.value.reminderTimes + (h to m)).distinct()
            .sortedWith(compareBy<Pair<Int, Int>> { it.first }.thenBy { it.second })
        setReminderTimes(updated)
    }

    fun setReminderTimes(times: List<Pair<Int, Int>>) {
        val clean = times.distinct()
            .map { (h, m) -> h.coerceIn(0, 23) to m.coerceIn(0, 59) }
            .sortedWith(compareBy<Pair<Int, Int>> { it.first }.thenBy { it.second })
            .ifEmpty { listOf(21 to 0) }
        val csv = UserPreferences.encodeReminderTimes(clean)
        val first = clean.first()
        prefs.edit()
            .putString(KEY_REMINDER_TIMES_CSV, csv)
            .putInt(KEY_REMINDER_HOUR, first.first)
            .putInt(KEY_REMINDER_MINUTE, first.second)
            .apply()
        _state.value = _state.value.copy(
            reminderTimesCsv = csv,
            reminderHour = first.first,
            reminderMinute = first.second,
        )
    }

    fun addReminderTime(hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        setReminderTimes(_state.value.reminderTimes + (h to m))
    }

    fun removeReminderTime(hour: Int, minute: Int) {
        val remaining = _state.value.reminderTimes.filterNot { it.first == hour && it.second == minute }
        if (remaining.isNotEmpty()) {
            setReminderTimes(remaining)
        }
    }

    fun setMultiAccountAndTransferEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MULTI_ACCOUNT_TRANSFER, enabled).apply()
        _state.value = _state.value.copy(multiAccountAndTransferEnabled = enabled)
    }

    private fun features(key: String): Set<Feature> =
        prefs.getStringSet(key, null).orEmpty().mapNotNull { name -> Feature.entries.firstOrNull { it.name == name } }.toSet()

    /** True until a new install has answered "What do you want to track?". */
    fun needsFeaturePick(): Boolean = !prefs.getBoolean(KEY_FEATURES_PICKED, false)

    fun featuresPicked() { prefs.edit().putBoolean(KEY_FEATURES_PICKED, true).commit() }

    /** The last "What's new" shown on this phone. */
    var whatsNewSeen: Int
        get() = prefs.getInt("whats_new_seen", 0)
        set(value) = prefs.edit().putInt("whats_new_seen", value).apply()

    /** Saves the first-launch choice: [on] is shown, every other part is hidden. */
    fun pickFeatures(on: Set<Feature>) {
        Feature.entries.filter { it != Feature.TRENDS }.forEach { setFeatureShown(it, it in on) }
        prefs.edit().putBoolean(KEY_FEATURES_PICKED, true).commit()
    }

    fun setFeatureShown(feature: Feature, shown: Boolean) {
        if (feature == Feature.BILLS) return setSubscriptionsAndRecurringEnabled(shown)
        val hidden = if (shown) _state.value.hiddenFeatures - feature else _state.value.hiddenFeatures + feature
        prefs.edit()
            .putStringSet(KEY_HIDDEN_FEATURES, (hidden - startingOff).map { it.name }.toSet())
            .putStringSet(KEY_TURNED_ON_FEATURES, (startingOff - hidden).map { it.name }.toSet())
            .apply()
        _state.value = _state.value.copy(hiddenFeatures = hidden)
    }

    fun setSubscriptionsAndRecurringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SUBSCRIPTIONS_RECURRING, enabled).apply()
        _state.value = _state.value.copy(subscriptionsAndRecurringEnabled = enabled)
    }

    fun setSubscriptionRenewalAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SUBSCRIPTION_ALERTS, enabled).apply()
        _state.value = _state.value.copy(subscriptionRenewalAlertsEnabled = enabled)
    }

    /** Sets or clears (amount 0) one category's monthly budget. */
    fun setCategoryBudget(categoryId: Long, amountMinor: Long) {
        val budgets = _state.value.categoryBudgets.toMutableMap()
        if (amountMinor > 0L) budgets[categoryId] = amountMinor else budgets.remove(categoryId)
        val csv = com.justtrack.app.domain.CategoryBudgetCodec.encode(budgets)
        prefs.edit().putString(KEY_CATEGORY_BUDGETS, csv).apply()
        _state.value = _state.value.copy(categoryBudgetsCsv = csv)
    }

    fun setWeekStartsOnSunday(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WEEK_STARTS_SUNDAY, enabled).apply()
        _state.value = _state.value.copy(weekStartsOnSunday = enabled)
    }

    fun setKeypadCalculatorLayout(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEYPAD_CALCULATOR, enabled).apply()
        _state.value = _state.value.copy(keypadCalculatorLayout = enabled)
    }

    /** The account a friend's paybacks last came into, to offer it first next time. */
    fun paybackAccountFor(person: String): Long? =
        prefs.getLong("payback_to_" + person.trim().lowercase(), -1L).takeIf { it > 0L }

    fun rememberPaybackAccount(person: String, accountId: Long) {
        prefs.edit().putLong("payback_to_" + person.trim().lowercase(), accountId).apply()
    }

    fun setShowCardShares(on: Boolean) {
        prefs.edit().putBoolean("show_card_shares", on).putBoolean("card_shares_decided", true).apply()
        _state.value = _state.value.copy(showCardShares = on)
    }

    /** True once the switch has been set, by you or automatically. */
    val cardSharesDecided: Boolean get() = prefs.getBoolean("card_shares_decided", false)

    fun setEntryHints(on: Boolean) {
        prefs.edit().putBoolean("entry_hints", on).apply()
        _state.value = _state.value.copy(entryHints = on)
    }

    /** A hint was closed; the third time, that kind stops showing. */
    fun closeHint(kind: String) {
        val n = prefs.getInt("hint_closed_$kind", 0) + 1
        prefs.edit().putInt("hint_closed_$kind", n).apply()
        if (n >= 3) _state.value = _state.value.copy(mutedHints = _state.value.mutedHints + kind)
    }

    fun resetHints() {
        prefs.edit().apply { HINT_KINDS.forEach { remove("hint_closed_$it") } }.apply()
        _state.value = _state.value.copy(mutedHints = emptySet(), entryHints = true)
        prefs.edit().putBoolean("entry_hints", true).apply()
    }

    fun setViaShown(id: String, shown: Boolean) {
        val hidden = if (shown) _state.value.hiddenVia - id else _state.value.hiddenVia + id
        prefs.edit().putStringSet(KEY_HIDDEN_VIA, hidden).apply()
        _state.value = _state.value.copy(hiddenVia = hidden)
    }

    fun setCustomVia(group: String, name: String, add: Boolean) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val id = "$group|$clean"
        val now = _state.value.customVia.filterNot { it.equals(id, ignoreCase = true) }.toSet() + if (add) setOf(id) else emptySet()
        prefs.edit().putStringSet(KEY_CUSTOM_VIA, now).apply()
        _state.value = _state.value.copy(customVia = now)
    }

    fun setShowMonthStrip(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_MONTH_STRIP, enabled).apply()
        _state.value = _state.value.copy(showMonthStrip = enabled)
    }

    fun setShowBudgetRings(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_BUDGET_RINGS, enabled).apply()
        _state.value = _state.value.copy(showBudgetRings = enabled)
    }

    companion object {
        private const val KEY_THEME_STYLE = "theme_style"
        private const val KEY_APPEARANCE_MODE = "appearance_mode"
        private const val KEY_CURRENCY = "default_currency"
        private const val KEY_WIDGET_PERIOD = "widget_period"
        private const val KEY_WIDGET_STYLE = "widget_style"
        private const val KEY_WIDGET_ACCOUNT_ID = "widget_account_id"
        private const val KEY_WIDGET_METRIC = "widget_metric"
        private const val KEY_WIDGET_HIDE_AMOUNTS = "widget_hide_amounts"
        private const val KEY_ANIMATIONS_ENABLED = "animations_enabled"
        private const val KEY_CHART_RING_SLOTS = "chart_ring_slots"
        private const val KEY_SHOW_RING_PCT = "show_ring_pct"
        private const val KEY_SHOW_BOTTOM_STRIP = "show_bottom_strip"
        private const val KEY_SMART_NOTE_AUTO_CAT = "smart_note_auto_cat"
        private const val KEY_HIDDEN_FEATURES = "hidden_features"
        private const val KEY_TURNED_ON_FEATURES = "turned_on_features"
        private const val KEY_DEFAULT_PERIOD = "default_period"
        private const val KEY_DEFAULT_LEDGER_BY_DAY = "default_ledger_by_day"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_BIOMETRIC_LOCK = "biometric_lock"
        private const val KEY_MONTHLY_BUDGET_MINOR = "monthly_budget_minor"
        private const val KEY_ACTIVE_TRIP_TAG = "active_trip_tag"
        private const val KEY_PRIVACY_BLUR = "privacy_blur"
        private const val KEY_MAIN_LAYOUT_STYLE = "main_layout_style"
        private const val KEY_HOME_BACKDROP_STYLE = "home_backdrop_style"
        private const val KEY_HOME_BACKDROP_INTENSITY = "home_backdrop_intensity"
        private const val KEY_HOME_BACKDROP_MOTION = "home_backdrop_motion"
        private const val KEY_EXCLUDE_OUTLIERS_AVG = "exclude_outliers_avg"
        private const val KEY_MONTHLY_INCOME_MINOR = "monthly_income_minor"
        private const val KEY_MONTHLY_WORK_HOURS = "monthly_work_hours"
        private const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
        private const val KEY_LAST_AUTO_BACKUP_DAY = "last_auto_backup_epoch_day"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_REMINDER_TIMES_CSV = "reminder_times_csv"
        private const val KEY_MULTI_ACCOUNT_TRANSFER = "multi_account_transfer"
        private const val KEY_SUBSCRIPTIONS_RECURRING = "subscriptions_recurring_enabled"
        private const val KEY_SUBSCRIPTION_ALERTS = "subscription_renewal_alerts_enabled"
        private const val KEY_CATEGORY_BUDGETS = "category_budgets"
        private const val KEY_WEEK_STARTS_SUNDAY = "week_starts_sunday"
        private const val KEY_KEYPAD_CALCULATOR = "keypad_calculator_layout"
        private const val KEY_SHOW_MONTH_STRIP = "show_month_strip"
        private const val KEY_HIDDEN_VIA = "hidden_via"
        private const val KEY_CUSTOM_VIA = "custom_via"
        val HINT_KINDS = listOf("owe", "payback", "refund", "transfer")
        private const val KEY_SHOW_BUDGET_RINGS = "show_budget_rings"
    }
}
