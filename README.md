# just.track

A fast, private expense tracker for Android. Log a spend in two taps, see where your money goes on one screen, and keep everything on your phone.

- **Offline by design.** The app has no `INTERNET` permission, so it cannot send your data anywhere. No accounts, ads or analytics.
- **Built for daily use.** A calculator keypad, smart category suggestions and home-screen widgets make logging quicker than opening a notes app.
- **More than a ledger.** Trips, splitting with friends, subscriptions, a wishlist and investments all live in the same app, in the same data.

Kotlin · Jetpack Compose · Material 3 · Room · Jetpack Glance · Android 8.0+ (API 26)

---

## Contents

- [What it does](#what-it-does)
- [How your data is kept](#how-your-data-is-kept)
- [Build and run](#build-and-run)
- [Project layout](#project-layout)
- [How it works](#how-it-works)
- [Working on the code](#working-on-the-code)
- [More documentation](#more-documentation)

---

## What it does

### Home: one screen for the month
- **Donut chart with a category ring.** Each slice is turned to sit next to its own category icon, so a big "House 73%" slice is right beside the House icon. Tap a slice to see its entries.
- **Swipe left or right** to move between days, weeks, months or years. You can also pick a custom range. Turning off animations makes changes instant.
- **Daily pace bar.** It shows how much you can spend per day for the rest of the month and still stay inside your budget.
- **Ledger view** lists entries by category or by day, with global search.
- **Custom look:**
  - 5 home layouts: ring, pie with recent entries, category bars, cards, daily timeline.
  - 6 to 12 icons on the ring.
  - Animated home backgrounds: Aurora, Spend Glow, Orbit Rings, Dot Grid, Soft Waves.
  - 16 colour themes, each with light and dark versions.

### Logging an expense
- **Calculator keypad:** type `120+45*2` and it works out the total.
- **Category suggestions from the note:** "petrol" or "rapido" picks the right category, learned from your history.
- **Saved items:** notes you use often come back with their usual amount and category.
- **Foreign currency:** enter an amount in another currency and it is converted to your main one.
- **Future dates:** a future-dated entry stays hidden until that day arrives.
- **Split with friends:**
  - Add any number of people, picked from your Settle-Up list or typed in.
  - Choose who paid and whether to split equally or by custom amounts.
  - Each friend's share is added to what they already owe you.

### Friend Settle-Up
- One balance per person: what they owe you and what you owe them.
- Settle all at once or one entry at a time.
- Any settle-up can be **undone for 24 hours**, even after closing the app, in case you tapped by accident.

### Trips
- Start a trip and new expenses are tagged to it. Trip spending can be left out of your monthly budget.
- Per-trip totals, your share, spend per day and a breakdown by category.
- **Day-by-day timeline** ("Day 2 · Sat 13 Dec · ₹3,240") with a small daily chart; tap a bar to jump to that day.
- Add people to a trip, split costs and settle up with each member.
- **Share a summary** through any app: totals, each day's spend and the fewest payments needed to settle everyone. Privacy mode hides the amounts here too.
- Tag older expenses to a trip after the fact.

### Subscriptions and bills
- Rent, Wi-Fi, streaming and EMIs with weekly, monthly, quarterly or yearly cycles.
- Grouped into Overdue, Due this week, Later this month, Upcoming and Paused.
- Shows the monthly and yearly cost, plus a 30-day strip marking every renewal day.
- **Pay** opens a filled-in expense you can edit before saving; saving moves the bill to its next due date.
- Swipe right on a bill to pay it, or left to skip a cycle. Both can be undone for 24 hours.
- Reminder notifications a chosen number of days before each due date.

### Also included
- **Analytics:** monthly trends, spend by weekday, biggest expenses, notes you repeat most, and a 6-month view for each category.
- **Wishlist:** save things you're thinking of buying, including links shared from shopping apps, and mark each one bought or skipped.
- **Investments:** mutual funds and stocks, with amount invested, current value and gain or loss.
- **Accounts:** optional separate wallets with transfers between them.
- **Home-screen widgets** (5 kinds):
  - Quick add
  - Daily pace
  - Category shortcuts
  - Today's spend
  - Budget bar

  All of them refresh after every change and have rounded corners on older Android versions too.
- **Privacy mode:** one tap on the eye icon hides every amount in the app as `₹••••`.
- **App lock:** optionally require your fingerprint or the phone's screen lock (PIN, pattern or password) when the app opens.
- **Reminders:** an optional daily nudge to log your spends.

---

## How your data is kept

| What | Where |
|---|---|
| Expenses, categories, trips, bills, wishlist, investments | Room (SQLite) database on the phone, `just_track.db` |
| Settings and theme | SharedPreferences, `just_track_prefs` |
| 24-hour undo history | SharedPreferences, `just_track_undo` |
| Backups you export | JSON or CSV files that you choose where to save |
| Automatic backup | A JSON file in `Downloads/JustTrack/` |

- **Import** history from a CSV, including exports from Monefy and Wallet Manager.
- **Restore** a full JSON backup at any time.
- **Updates never delete data.** Every database change ships with an explicit migration; the database is currently version 11.
- **A note on Android backup:** the app has no network access of its own. However, `android:allowBackup` is on, so if you have Google device backup turned on, Android itself may include the app's data in your device backup.

---

## Build and run

You need **JDK 17** and the **Android SDK** (compile SDK 36).

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

Run the unit tests and build a debug APK:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

The APK is written to `app\build\outputs\apk\debug\app-debug.apk`.

Install on a connected phone as an update that keeps your data:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

> Always use `install -r`. Never uninstall first: uninstalling deletes every expense on the phone. An update only works if the new APK is signed with the same key as the installed one. A debug build from a different computer has a different key and will be refused.

### Release builds
`assembleRelease` minifies the code and signs it with your key. The build looks for the key in this order:
1. The environment variables `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`.
2. A `keystore.properties` file in the project root.
3. A `~/.just-track-keystore.properties` file.

Each properties file needs `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. The environment variables `VERSION_CODE` and `VERSION_NAME` set the app version.

---

## Project layout

```
app/src/main/kotlin/com/justtrack/app/
├── MainActivity.kt            Entry point: app lock, theme, launch intents
├── Navigation.kt              Screens and how they connect (Navigation 3)
├── data/
│   ├── TrackerRepository.kt   The only code that talks to the database
│   ├── local/                 Room entities, DAOs and migrations, preferences, undo journal
│   └── transfer/              CSV import, JSON/CSV backup, automatic backup
├── domain/                    Plain Kotlin logic with no Android code, unit-tested
│   ├── CalculatorEngine.kt      Keypad maths and money formatting
│   ├── TripSettlementEngine.kt  Splitting and settling shares
│   ├── TripDebtSimplifier.kt    Fewest payments to settle a group
│   ├── BillingCycleHelper.kt    Due dates and monthly/yearly cost
│   ├── RingAlignment.kt         Places donut slices next to their icons
│   └── …                        Periods, currency, item presets, trip summary
├── notifications/             Daily and bill reminders, boot and update re-scheduling
├── widget/                    The five Glance home-screen widgets
└── ui/
    ├── TrackerViewModel.kt    Screen state built from the database and settings
    ├── home/  entry/  ledger/  insights/  trips/
    ├── subscriptions/  wishlist/  investments/  settings/
    ├── components/            Donut chart, home backgrounds, undo strip
    └── theme/                 Colour themes, typography, haptics
```

Unit tests are in `app/src/test/kotlin/com/justtrack/app/domain/`.

---

## How it works

- **One-way data flow.** Room and the preferences emit Kotlin Flows. `TrackerViewModel` combines them into one `TrackerUiState`, and Compose screens draw from that state. User actions call ViewModel functions, which write through `TrackerRepository`.
- **Money is stored as whole numbers** in minor units: ₹12.50 is stored as `1250`. This avoids rounding errors. `MoneyFormat` handles display and the privacy mask.
- **Splits and settle-ups are stored on the expense itself:**
  - `tripSplitWith`: who shares it.
  - `tripSplitShares`: each person's share.
  - `tripPaidBy`: set when a friend paid.
  - `tripSettledMinor` / `tripSettledShares`: what has been paid back.

  Friend Settle-Up and trip balances are calculated from these fields, so a balance never goes stale.
- **Undo** saves the settlement fields from before and after each change. An undo only restores an entry if it still matches the "after" state, so it never overwrites an edit you made later.
- **Widgets** reload their data on every change, using a refresh stamp in the Glance state. Without it, a widget would keep showing its first snapshot.

---

## Working on the code

These rules protect real users' data.

1. **Never use a destructive migration.** A schema change needs a version bump and an explicit `Migration(n, n + 1)` in `JustTrackDatabase.kt`.
2. **Every amount shown on screen passes `masked = LocalPrivacyBlur.current`**, so privacy mode hides it.
3. **Do not add the `INTERNET` permission.**
4. **Do not rename category icon keys.** Saved categories and backups refer to them by name.
5. **Keep logic in `domain/`, where it can be tested,** and add a unit test when you change it.

---

## More documentation

- [AGENT.md](AGENT.md): engineering conventions and data-layer rules
- [DESIGN.md](DESIGN.md): design system, themes and screen structure
