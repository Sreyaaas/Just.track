# AGENT.md — Engineering Guide for `just.track`

This file documents the repository layout, build/test toolchain, data layer, and conventions for AI coding agents working on `c:\SaaS\just-track`.

---

## 1. Tech Stack & Toolchain

- **Language:** Kotlin (JVM 17)
- **UI:** Jetpack Compose + Material 3 (`MaterialTheme`, `ModalBottomSheet`, `LazyVerticalGrid`, `NavDisplay` from Navigation 3)
- **Local Database:** Room (`version = 4`, SQLite, offline-only)
- **Preferences:** `SharedPreferences` via `AppPreferences.kt`
- **Home Widget:** Jetpack Glance (`MonefyWidget.kt` / `MonefyWidgetReceiver`)
- **Security:** `androidx.biometric` fingerprint lock + zero `INTERNET` permission in `AndroidManifest.xml`

### Build & Test Commands (Windows PowerShell)

> Always set `JAVA_HOME` to JDK 17 and pass `--no-daemon` to Gradle. Use `;` instead of `&&` in Windows PowerShell 5.1.

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

# Run unit tests + build debug APK
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

### Deploy to Connected Device via ADB

```powershell
$adb = "C:\Users\sreya\AppData\Local\Android\Sdk\platform-tools\adb.exe"
& $adb install -r "app\build\outputs\apk\debug\app-debug.apk"
& $adb shell am start -n "com.justtrack.app/.MainActivity"
```

---

## 2. Project Structure

```
app/src/main/kotlin/com/justtrack/app/
├── MainActivity.kt                  # Entry point, biometric prompt, JustTrackTheme host
├── Navigation.kt                    # Navigation 3 backStack & route wiring
├── data/
│   ├── TrackerRepository.kt         # Single source of truth over DAOs, CSV/JSON backup & widget sync
│   ├── local/
│   │   ├── TrackerDatabase.kt       # Room DB (version = 4) + MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4
│   │   ├── Entities.kt              # AccountEntity, CategoryEntity, TransactionEntity, InvestmentEntity, TripEntity
│   │   ├── Daos.kt                  # Room DAOs + TransactionDetailRow / AccountBalanceRow projections
│   │   ├── AppPreferences.kt        # SharedPreferences wrapper (theme, animations, haptics, biometric, privacyBlur, widget)
│   │   └── PresetCatalog.kt         # Default accounts/categories + CategoryIconCatalog (75+ Material Rounded icons)
│   └── transfer/
│       ├── MonefyCsvParser.kt       # Offline CSV import parser
│       └── BackupSerializer.kt      # JSON & CSV export/restore
├── domain/
│   └── CalculatorEngine.kt          # Expression evaluator, MoneyFormat (with masked privacy blur), PeriodFilter
├── ui/
│   ├── TrackerViewModel.kt          # StateFlow orchestration, insights, settle-up, trips, investments
│   ├── theme/Theme.kt               # 12 Material 3 themes, LocalTrackerColors, LocalAnimationsEnabled, LocalHapticsEnabled, LocalPrivacyBlur
│   ├── components/RadialDonutChart.kt
│   ├── home/HomeScreen.kt           # Top bar (with Privacy Blur eye), period switcher, donut/strip, sidebar drawer
│   ├── entry/QuickEntrySheet.kt     # 1-2-3-top calculator numpad, ÷2 split, smart-note auto-category, trip tagger
│   ├── ledger/TransactionsView.kt   # Expandable category/day ledger + GlobalSearchSheet
│   ├── insights/
│   │   ├── AnalyticsScreen.kt       # Spend analytics dashboard
│   │   └── CategoryInsightsAndSettleUp.kt # 6m trend + heatmap modal + Friend Settle-Up screen
│   ├── trips/TripsScreen.kt         # Multi-trip manager, category breakdowns & bulk past-payment tagger
│   ├── investments/InvestmentsScreen.kt
│   └── settings/SettingsAndImportScreen.kt # Customize, drag-drop Categories + Icon Picker Sheet, Widget, Data
└── widget/
    └── MonefyWidget.kt              # Jetpack Glance home-screen widget
```

---

## 3. Critical Rules & Invariants

1. **Preserve User Data & Migrations:**
   - Never use `fallbackToDestructiveMigration()`. Any Room schema change requires incrementing `version` and adding an explicit `Migration(n, n+1)` in `TrackerDatabase.kt`.
   - Keep `accounts` table and `TransactionEntity.accountId` intact under the hood so existing SQLite rows and CSV backups restore seamlessly, even though Accounts UI is hidden.
2. **Category Icon Keys (`PresetCatalog.kt`):**
   - Never rename or remove existing `CategoryIconCatalog.options` keys (`food`, `transport`, `petrol`, `house`, `friends`, `person`, `sports`, `health`, `entertainment`, `books`, `school`, `tech`, `trip`, `gifts`, `eggs`, `toiletry`, `bills`, `clothes`, `phone`, `pets`, `shopping`, `work`, `savings`, `receive`, `bank`, `wallet`, `card`, `cash`, `money`, `heart`, `star`, etc.) — existing categories reference them by string key.
3. **Privacy Blur Everywhere:**
   - Any new money display MUST pass `masked = LocalPrivacyBlur.current` to `MoneyFormat.format(...)` or `MoneyFormat.formatCompact(...)`.
4. **No Legacy Branding & Offline-Only:**
   - Never display `"Monefy"` in UI strings, widget headers, or theme names — use **`just.track`**.
   - Never add `INTERNET` permission to `AndroidManifest.xml`.
5. **Unit Tests:**
   - Keep `CalculatorEngineTest` and `MonefyCsvParserTest` passing (`testDebugUnitTest`).
