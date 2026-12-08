# AGENT.md: engineering guide for just.track

This file is for anyone changing the code, human or AI agent. It covers the toolchain, where things live, how data flows and the rules that keep users' data safe. For what the app does, see [README.md](README.md). For the look and screen structure, see [DESIGN.md](DESIGN.md).

---

## 1. Stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.3, JVM target 17 |
| UI | Jetpack Compose (BOM 2026.03), Material 3 |
| Navigation | Navigation 3 (`NavDisplay` with `NavKey` routes) |
| Database | Room, **version 11**, file `just_track.db` |
| Settings | SharedPreferences `just_track_prefs` through `AppPreferences` |
| Undo history | SharedPreferences `just_track_undo` through `UndoJournal` |
| Widgets | Jetpack Glance, 5 widgets |
| Serialization | kotlinx.serialization (JSON backup, undo journal) |
| Build | AGP 9, compileSdk 36, minSdk 26 |

The manifest asks only for `USE_BIOMETRIC`, `VIBRATE`, `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED`. There is no `INTERNET` permission.

---

## 2. Build, test, install

Use JDK 17 and `--no-daemon`. In Windows PowerShell 5.1, chain commands with `;`, not `&&`.

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

### Installing on a phone that holds real data

The main test phone holds years of real expenses. Treat it as production.

1. **Back up first.** Copy the database and prefs off the phone into a dated `phone-backup-<date>/` folder (git-ignored).
2. **Check the signing key.** The new APK's certificate must match the installed app, or the update is refused.
3. **Install as an update only:**

   ```powershell
   $adb = "C:\Users\sreya\AppData\Local\Android\Sdk\platform-tools\adb.exe"
   & $adb install -r "app\build\outputs\apk\debug\app-debug.apk"
   & $adb shell am start -n "com.justtrack.app/.MainActivity"
   ```

4. **Compare after.** Row counts per table and the expense sum must match the numbers from before the install.

Never run `adb uninstall`, never `pm clear`, never install without `-r`. Each of these deletes every expense on the phone.

---

## 3. Project layout

```
app/src/main/kotlin/com/justtrack/app/
├── MainActivity.kt              App lock (biometric or device credential), theme host, launch intents
├── Navigation.kt                NavKeys and the back stack
├── data/
│   ├── TrackerRepository.kt     The only class that writes to Room
│   ├── local/
│   │   ├── JustTrackDatabase.kt Room DB v11 + MIGRATION_1_2 … MIGRATION_10_11
│   │   ├── Entities.kt          Account, Category, Transaction, Investment, Trip, WishlistItem, SavedItemPreset, RecurringBill
│   │   ├── Daos.kt              DAOs and query projections
│   │   ├── AppPreferences.kt    Settings and the enums behind them (themes, layouts, widget styles …)
│   │   ├── PresetCatalog.kt     Default categories, CategoryIconCatalog
│   │   └── UndoJournal.kt       24-hour undo entries (UndoKind, UndoEntry, codec)
│   └── transfer/
│       ├── ExternalAppCsvImporter.kt  CSV import (Monefy, Wallet Manager)
│       ├── MonefyCsvParser.kt         Monefy CSV format
│       ├── JsonBackupManager.kt       Full JSON backup and restore, CSV export
│       └── AutoBackupManager.kt       Daily JSON to Downloads/JustTrack/
├── domain/                      Pure Kotlin, no Android imports, unit-tested
│   ├── CalculatorEngine.kt      Keypad expressions, MoneyFormat (with privacy mask)
│   ├── PeriodRange.kt           Day/week/month/year/custom ranges
│   ├── TripSplitCodec.kt        Encode/decode "name=minor;…" shares, equal split
│   ├── TripSettlementEngine.kt  Per-person balances from split fields
│   ├── TripDebtSimplifier.kt    Fewest payments to settle a group
│   ├── TripSummaryFormatter.kt  Share-sheet text for a trip
│   ├── BillingCycleHelper.kt    Next due date, monthly/yearly cost
│   ├── RingAlignment.kt         Rotates donut slices to sit beside their icons
│   ├── SpendAnalysisHelper.kt   Analytics aggregates
│   ├── ItemPresetMatcher.kt     Note → saved item / category suggestion
│   ├── CurrencyConverter.kt     Foreign amount → main currency
│   ├── LifeHoursHelper.kt       Cost in hours of work
│   └── WishlistShareParser.kt   Links shared in from shopping apps
├── notifications/
│   └── ReminderNotifications.kt Daily reminder, bill reminders, boot / update receiver
├── widget/
│   └── JustTrackWidget.kt       SnapshotGlanceWidget base + 5 widgets and receivers
└── ui/
    ├── TrackerViewModel.kt      Builds TrackerUiState; every user action goes through here
    ├── components/              RadialDonutChart, HomeBackdrop, RecentUndoStrip
    ├── home/HomeScreen.kt       Top bar, drawer, period swipe, home layouts
    ├── entry/QuickEntrySheet.kt Keypad, chips, friend split panel, bill payment banner
    ├── ledger/TransactionsView.kt  Category/day ledger, global search
    ├── insights/                AnalyticsScreen, CategoryInsightsAndSettleUp (insights sheet + Settle-Up)
    ├── trips/                   TripsScreen (list), TripDetailScreen (timeline, members, share)
    ├── subscriptions/SubscriptionsScreen.kt
    ├── wishlist/WishlistScreen.kt
    ├── investments/InvestmentsScreen.kt
    ├── settings/SettingsAndImportScreen.kt  Tabs: Customize, Categories, Widget, Data
    └── theme/                   Color (16 schemes), Theme, Type, Haptics
```

Routes in `Navigation.kt`: `Main`, `Analytics`, `Trips`, `TripDetail(…)`, `SettleUp`, `Subscriptions`, `Wishlist`, `Investments`, `Settings`.

Launch intents handled by `MainActivity`:
- `justtrack://entry?type=EXPENSE` opens the entry sheet (used by widgets).
- `ACTION_SEND` with `text/plain` adds a wishlist item.

---

## 4. How data flows

1. Room DAOs and `AppPreferences` expose Flows.
2. `TrackerViewModel` combines them into one `TrackerUiState`. It drops an emission whose period/account key no longer matches the current filters, so a fast swipe never shows a stale period.
3. Screens read `uiState` and call ViewModel functions. Those functions write through `TrackerRepository`.
4. After every write the repository's `onDataChanged` hook calls `JustTrackWidgetUpdater.refreshAll`, which bumps a refresh stamp in each widget's Glance state so it reloads its data.

### Money
- Stored as `Long` minor units: ₹12.50 is `1250`. Never use `Float` or `Double` for stored amounts.
- Shown with `MoneyFormat.format(...)` or `MoneyFormat.formatCompact(...)`.

### Splits and settle-up
These are stored on `TransactionEntity`, not in a separate table:

| Field | Meaning |
|---|---|
| `tripSplitWith` | Names sharing the expense |
| `tripSplitShares` | Each person's share, encoded `name=minor;…` by `TripSplitCodec` |
| `tripOwedMinor` | Total others owe you (or you owe, when a friend paid) |
| `tripPaidBy` | Set when a friend paid |
| `tripSettledMinor`, `tripSettledShares` | What has been paid back |

`settleUpPeople` and trip member balances are always computed from these fields. Names match case-insensitively, so a split with "priya" adds to Priya's existing balance.

### 24-hour undo
- `UndoJournal` stores entries of kind `FRIEND_SETTLEMENT`, `TRIP_SETTLEMENT`, `BILL_PAYMENT` and `BILL_SKIP`. Entries older than 24 hours are pruned on read.
- Each settlement entry keeps the settled fields from before and after the change. Undo restores a transaction only if its current fields still equal the "after" snapshot, so a later edit is never overwritten.
- Bill entries keep the bill's previous due and paid dates. Undoing a payment also deletes the logged expense if it still exists.
- The UI shows these through `RecentUndoStrip` on Settle-Up and Subscriptions.

### Bill payment
`startBillPayment(bill)` opens the entry sheet pre-filled (`EntrySheetRequest.sourceBill`). Saving the expense calls `advanceRecurringBill`, which moves the next due date by one cycle and records an undo entry. Editing the amount at payment time does not change the bill's stored amount.

---

## 5. Rules

1. **No destructive migrations.** Never call `fallbackToDestructiveMigration()`. A schema change bumps the version in `JustTrackDatabase.kt` and adds an explicit `Migration(n, n + 1)`. Prefer adding nullable columns or columns with defaults.
2. **Enum names are stored.** `AppThemeStyle`, `MainLayoutStyle`, `WidgetStyle` and the other preference enums are saved by name. Add new values; never rename or remove existing ones.
3. **Category icon keys are stored.** Never rename or remove keys in `CategoryIconCatalog` (`food`, `transport`, `petrol`, `house`, `friends`, `bills`, `shopping`, `trip` …). Categories and backups refer to them by string.
4. **Privacy mask everywhere.** Every amount shown in the app, in a widget or in shared text passes `masked = LocalPrivacyBlur.current` (or the widget's mask setting).
5. **Offline only.** Do not add the `INTERNET` permission or any networking library.
6. **No "Monefy" in the UI**, except where it names an import source.
7. **Logic lives in `domain/`** and gets a unit test. Composables should format and lay out, not calculate.
8. **Plain copy.** Short, factual labels. No exclamation marks or marketing lines in strings or comments.

---

## 6. Tests

`app/src/test/kotlin/com/justtrack/app/`:

| File | Covers |
|---|---|
| `domain/CalculatorEngineTest` | Keypad expressions, money formatting |
| `domain/PeriodAndHelpersTest` | Period ranges and small helpers |
| `domain/ItemPresetAndBillingTest` | Item suggestions, billing cycles |
| `domain/TripSplitAndAnalysisTest` | Share codec, equal split remainders, analytics |
| `domain/TripSettlementEngineTest` | Trip balances |
| `domain/FriendSettlementEngineTest` | Friend Settle-Up balances |
| `domain/TripSummaryFormatterTest` | Share text, masked output |
| `domain/RingAlignmentTest` | Slice/icon alignment and icon spacing |
| `data/transfer/MonefyCsvParserTest` | Monefy CSV import |
| `data/transfer/WalletManagerCsvParserTest` | Wallet Manager CSV import |

All must pass before an APK goes on a phone.

---

## 7. Working with agents

- Mechanical work (copy sweeps, wide read-only searches, running the build and reporting errors) can go to a smaller, cheaper model.
- Design decisions and changes to data or settlement logic stay with the main model and need a unit test.
