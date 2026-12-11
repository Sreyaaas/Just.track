# AGENT.md: engineering guide for just.track

This file is for anyone changing the code, human or AI agent. It covers the toolchain, where things live, how data flows and the rules that keep users' data safe. For what the app does, see [README.md](README.md). For the look and screen structure, see [DESIGN.md](DESIGN.md).

---

## 1. Stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.3 (Multiplatform), JVM target 17; Swift for the iPhone screens |
| UI | Jetpack Compose (BOM 2026.03), Material 3 |
| Navigation | Navigation 3 (`NavDisplay` with `NavKey` routes) |
| Database | Room (Kotlin Multiplatform), **version 20**, file `just_track.db`, defined in `shared/` |
| Settings | SharedPreferences `just_track_prefs` through `AppPreferences` |
| Undo history | SharedPreferences `just_track_undo` through `UndoJournal` |
| Widgets | Jetpack Glance, 7 widgets |
| Serialization | kotlinx.serialization (JSON backup, undo journal) |
| Build | AGP 9, compileSdk 36, minSdk 26; iOS 17+ via XcodeGen |
| Version | From git: `versionName` = latest `v*` tag (+ commits since), `versionCode` = commit count |

The manifest asks only for `USE_BIOMETRIC`, `NFC`, `VIBRATE`, `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED`. There is no `INTERNET` permission: the ML Kit text reader asks for it and for `ACCESS_NETWORK_STATE`, and the manifest removes both, along with its reporting services. Keep those `tools:node="remove"` lines; `SharingTest` checks the permissions.

---

## 2. Build, test, install

Use JDK 17 and `--no-daemon`. In Windows PowerShell 5.1, chain commands with `;`, not `&&`.

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat testDebugUnitTest :shared:testAndroidHostTest assembleDebug --no-daemon
```

To check the shared code has nothing Android- or Java-only in it (what the iPhone build needs):

```powershell
.\gradlew.bat :shared:compileCommonMainKotlinMetadata --no-daemon
```

The full iPhone build only runs on a Mac; GitHub Actions does it in `.github/workflows/ios.yml`, then runs the app's self-check (`iosApp/JustTrack/App/SelfCheck.swift`) in a simulator and saves screenshots. Category icons are stored as keys: a new key needs an icon in both `CategoryIconCatalog.kt` and `iosApp/JustTrack/Design/Icons.swift`.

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

Phones running the GitHub release APK are not debuggable, so their data can't be copied off with `run-as`. Only install a release build signed with the same key on them, and only after the owner agrees.

### Release-only bugs

Release builds are shrunk by R8; debug builds are not. Anything created by reflection (WorkManager input mergers and workers, which Glance widgets depend on) needs a keep rule in `app/proguard-rules.pro`, or it works in debug and breaks in the release APK. When something works on the debug phone but not for users, build `assembleRelease` and check the log for `InstantiationException` or `NoSuchMethodException`.

---

## 3. Project layout

```
shared/src/                      Kotlin Multiplatform: Android + iPhone
├── commonMain/kotlin/com/justtrack/app/
│   ├── data/local/
│   │   ├── JustTrackDatabase.kt Room DB v20 definition (@ConstructedBy, shared by both platforms)
│   │   ├── Entities.kt          Account, Category, Transaction, Investment, Trip, WishlistItem, SavedChat, SavedItemPreset, RecurringBill
│   │   ├── SectionEntities.kt, SectionDaos.kt  Cards and coupons, places, watchlist, side jobs
│   │   ├── Daos.kt              DAOs and query projections (all suspend or Flow)
│   │   ├── PresetCatalog.kt     Default accounts and categories
│   │   ├── UndoModels.kt        24-hour undo entries and their codec
│   │   └── Time.kt              nowMillis() for any platform
│   ├── data/
│   │   ├── TrackerRepository.kt The only class that writes to Room, on both platforms
│   │   └── transfer/JsonBackupManager.kt  Full JSON backup and restore, CSV export
│   ├── domain/                  All the money, date, split, period, billing and analysis rules
│   └── shared/                  What the iPhone app calls: Tracker (reads and writes), Screens, MonthView, Splits, Texts
├── androidMain/kotlin/com/justtrack/app/
│   ├── data/local/JustTrackDatabaseBuilder.kt  getInstance(context) + MIGRATION_1_2 … MIGRATION_13_14
│   └── domain/JcaBackupCipher.kt  Backup encryption with javax.crypto
├── androidHostTest/             JUnit tests for the shared logic
└── iosMain/kotlin/com/justtrack/app/shared/IosStore.kt  sharedTracker(): database in Application Support

iosApp/                          SwiftUI app and widgets; see iosApp/README.md and iosApp/SETUP.md

app/src/main/kotlin/com/justtrack/app/
├── MainActivity.kt              App lock (biometric or device credential), theme host, launch intents
├── Navigation.kt                NavKeys and the back stack
├── data/
│   ├── TrackerRepositoryAndroid.kt  Android-only parts of the repository, such as CSV import
│   ├── local/
│   │   ├── AppPreferences.kt    Settings and the enums behind them (themes, layouts, widget styles …)
│   │   ├── CategoryIconCatalog.kt  Icon keys and their Material icons
│   │   └── UndoJournal.kt       Stores the 24-hour undo entries
│   └── transfer/
│       ├── ExternalAppCsvImporter.kt  CSV import (Monefy, Wallet Manager)
│       ├── MonefyCsvParser.kt         Monefy CSV format
│       └── AutoBackupManager.kt       Daily JSON to Downloads/JustTrack/
├── notifications/
│   ├── ReminderNotifications.kt Daily reminder, bill reminders, boot / update receiver
│   └── EveningNotices.kt, SectionNotices.kt  The evening check, one function per kind of notification
├── widget/
│   ├── JustTrackWidget.kt       LiveWidget base, the money snapshot, the original 4×2 widget
│   ├── WidgetKit.kt             Colours, buttons, rings, meters and bars the others share
│   ├── MoneyWidgets.kt          Budget, today, quick add, daily allowance
│   ├── ChatsWidget.kt, TripWidget.kt
│   └── WidgetCatalog.kt         The list of widgets, previews for settings and the picker, sample data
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
    ├── chats/SavedChatsScreen.kt
    ├── sections/                SectionKit (shared pieces), SectionsViewModel, SharedItemSheet (what another app shared)
    ├── cards/                   CardsScreen, CardOnExpense (the "Deduct from" box in the entry sheet), CreditCardsUi, CreditArt, CardSecretsUi
    │                            A credit card is a CardEntity joined to an account of its own: owed = that balance below zero.
    │                            Card numbers live only in lock/CardSafe.kt. Never put them in Room, backups or logs.
    ├── places/, watchlist/, sideincome/
    ├── investments/InvestmentsScreen.kt
    ├── settings/SettingsAndImportScreen.kt  Tabs: Customize, Categories, Widget, Data
    └── theme/                   Color (16 schemes), Theme, Type, Haptics
```

Routes in `Navigation.kt`: `Main`, `Analytics`, `Trips`, `TripDetail(…)`, `SettleUp`, `Subscriptions`, `Wishlist`, `SavedChats`, `Investments`, `CardsAndCoupons`, `SideIncome`, `PlacesPage`, `WatchlistPage`, `Settings`.

Every section is a `Feature` (`data/local/Feature.kt`). New ones that aren't about money get `startsOff = true`, so they stay hidden until turned on.

Launch intents handled by `MainActivity`:
- `justtrack://entry?type=EXPENSE` opens the entry sheet (used by widgets). Add `&trip=Goa` to log it to a trip.
- `justtrack://trip?name=Goa` opens a trip; without a name, the list of trips.
- `justtrack://chats` opens Saved chats.
- `ACTION_SEND` with `text/plain`: a link to an AI chat, or anything shared by an AI app, opens Saved chats; any other link adds a wishlist item. `ShareTargets` puts both in the share sheet, Saved chats first.

After changing how a widget looks, redraw its picker pictures: `WIDGET_PREVIEWS=1 ./gradlew :app:testDebugUnitTest --tests "*WidgetPreviewsTest*"`.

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

1. **No destructive migrations.** Never call `fallbackToDestructiveMigration()`. A schema change bumps the version in `shared/.../JustTrackDatabase.kt` and adds an explicit `Migration(n, n + 1)` in `JustTrackDatabaseBuilder.kt`. Moving code must not change the schema: the Room identity hash in the generated `JustTrackDatabase_Impl` must match the one on the phone. Prefer adding nullable columns or columns with defaults.
2. **Enum names are stored.** `AppThemeStyle`, `MainLayoutStyle`, `WidgetStyle` and the other preference enums are saved by name. Add new values; never rename or remove existing ones.
3. **Category icon keys are stored.** Never rename or remove keys in `CategoryIconCatalog` (`food`, `transport`, `petrol`, `house`, `friends`, `bills`, `shopping`, `trip` …). Categories and backups refer to them by string.
4. **Privacy mask everywhere.** Every amount shown in the app, in a widget or in shared text passes `masked = LocalPrivacyBlur.current` (or the widget's mask setting).
5. **Offline only.** Do not add the `INTERNET` permission or any networking library.
6. **No "Monefy" in the UI**, except where it names an import source.
7. **Logic lives in `shared/`** and gets a unit test, in `commonMain` whenever it can (no `java.*`, no `android.*`) so the iPhone app can use it. Composables should format and lay out, not calculate.
8. **Plain copy.** Short, factual labels. No exclamation marks or marketing lines in strings or comments.
9. **One commit per change**, authored by the owner only, with no AI co-author lines.
10. **Every release has a changelog.** See section 8.

---

## 6. Tests

Logic tests are in `shared/src/androidHostTest/kotlin/com/justtrack/app/`; app tests (CSV import, window layout) in `app/src/test/kotlin/com/justtrack/app/`. Run both with `testDebugUnitTest :shared:testAndroidHostTest`.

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
| `domain/GiftPoolTest`, `RecurringIouTest`, `CatchUpTest` | Gift pools, monthly entries, quiet-days nudge |
| `domain/SpendAnalysisTest`, `TripShareTest`, `UpiLinkTest` | Analysis, trip share files, UPI links |
| `data/transfer/MonefyCsvParserTest` | Monefy CSV import |
| `data/transfer/WalletManagerCsvParserTest` | Wallet Manager CSV import |

All must pass before an APK goes on a phone.

---

## 7. Working with agents

- Mechanical work (copy sweeps, wide read-only searches, running the build and reporting errors) can go to a smaller, cheaper model.
- Design decisions and changes to data or settlement logic stay with the main model and need a unit test.

---

## 8. Releases

1. **Write the changelog first.** Add a `## vX.Y.Z` section to the top of `CHANGELOG.md` with **New**, **Improved** and **Fixed** lists, in plain words a user understands. Every release must have one: `release.yml` copies that exact section into the GitHub Release notes.
2. Commit it, then tag and push: `git tag vX.Y.Z` and `git push origin vX.Y.Z`.
3. `.github/workflows/release.yml` runs all tests, builds the signed APK (`just-track-vX.Y.Z.apk`) and publishes the release.
4. Check the release page shows the notes and the APK.

## Two branches

`main` is what gets released. `personal` is `main` plus Places, the watchlist, side income and reading payment screenshots, for the owner's own phone; never release or tag it. Do shared work on `main`, then merge `main` into `personal`, never the other way. Their tables stay in `main`'s database on purpose: both branches need the same version number, so a phone can move between them and backups restore on either.
