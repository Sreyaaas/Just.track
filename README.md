# just.track

A fast, private expense tracker for Android, with an iPhone app on the way. Log a spend in two taps, see where your money goes on one screen, and keep everything on your phone.

- **Offline by design.** The app has no `INTERNET` permission, so it cannot send your data anywhere. No accounts, ads or analytics.
- **Built for daily use.** A calculator keypad, smart category suggestions and home-screen widgets make logging quicker than opening a notes app.
- **More than a ledger.** Trips, splitting with friends, subscriptions, a wishlist and investments all live in the same app, in the same data.

Kotlin Multiplatform · Jetpack Compose · Material 3 · Room · Jetpack Glance · SwiftUI · Android 8.0+ (API 26), iOS 17+

---

## Contents

- [What it does](#what-it-does)
- [How your data is kept](#how-your-data-is-kept)
- [Build and run](#build-and-run)
- [iPhone app](#iphone-app)
- [Releases](#releases)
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
- Any settle-up can be **undone for 24 hours** from the ⋮ menu, even after closing the app.
- **Monthly entries:** your half of the Wi-Fi or rent adds itself on the same day each month.
- **Gift pools:** collect from friends for a gift and see who has paid in.
- **Ask to pay or pay back** with a UPI QR code or pay link, and set a reminder per friend.

### Trips
- Start a trip and new expenses are tagged to it. Trip spending can be left out of your monthly budget.
- Per-trip totals, your share, spend per day and a breakdown by category.
- **Day-by-day timeline** ("Day 2 · Sat 13 Dec · ₹3,240") with a small daily chart; tap a bar to jump to that day.
- Add people to a trip, split costs whoever paid, and settle the whole group with the fewest payments.
- **Share a summary** through any app: totals, each day's spend and the fewest payments needed to settle everyone. Privacy mode hides the amounts here too.
- Tag older expenses to a trip after the fact.
- **Send trip updates to the people on it** as a file. They see what is new, changed or deleted and pick what to take; likely duplicates are flagged.
- **Savings goal:** save up for a trip from its ⋮ menu.

### Subscriptions and bills
- Rent, Wi-Fi, streaming and EMIs with weekly, monthly, quarterly or yearly cycles.
- Grouped into Overdue, Due this week, Later this month, Upcoming and Paused.
- Shows the monthly and yearly cost, plus a 30-day strip marking every renewal day.
- **Pay** opens a filled-in expense you can edit before saving; saving moves the bill to its next due date.
- Swipe right on a bill to pay it, or left to skip a cycle. Both can be undone for 24 hours.
- Reminder notifications a chosen number of days before each due date.
- **Free trials** warn you before they charge, and **refunds** you're waiting for remind you when they're late.

### Cards & coupons
- **Credit cards:** what you owe, the limit, the bill and when it is due. Pick the card on an expense and it adds to what is outstanding; paying the bill is a transfer, so nothing is counted twice.
- Balances for your metro card, FASTag, EV charging, wallets and gift cards, with one-tap top-ups.
- Metro cards are drawn after the real ones: Bharat Yatra, Namma Metro, Delhi, Mumbai, Chennai, Hyderabad, Kolkata, Kochi and more.
- **Tap to add:** hold a card to a phone with NFC and the app fills in what kind it is, with its number and expiry if the card gives them out.
- **Card numbers are optional and locked.** They are encrypted with a key in the phone's secure hardware that only works after your fingerprint or phone lock. They are not in the database, backups or screenshots.
- **Deduct from Metro card** appears on an expense that mentions it. The ride is a normal expense and the balance goes down too; a top-up only moves money, so nothing is counted twice.
- A warning when a card runs low, and a way to correct the balance.
- Coupon codes, vouchers and promised cashback, with reminders before they end.

### Metro
Off until you turn it on in Settings → Features.
- Maps, fares, exits and routes for Bengaluru, Mumbai and Delhi, all offline, with the fare, the time and where to change.
- Next trains are estimates from first and last trains and how often they run, not live times.
- A metro ride on an expense fills in From and To from your note.

### Tickets and Watchlist
Both are off until you turn them on in Settings → Features.
- **Tickets:** flights, trains, buses, stays and shows in one wallet, added from a screenshot, PDF or email that's read on your phone.
- **Watchlist:** films, series, books and games, with the episode you're on. Shows what each subscription costs per title and points out ones you don't use.
- Nothing is looked up online: they use only what comes with the link or file.

### Also included
- **Spend analysis:** how this period compares with the last, what changed, where it went, small spends that add up, a calendar and the biggest expenses.
- **App lock:** your fingerprint, the phone's lock, or a separate PIN or password for this app. The code is never stored, only a slow hash signed by a key that stays in the phone's secure hardware.
- **Payment screenshots:** share one from GPay, PhonePe, Paytm or any other app, and a new expense opens with the amount, name, note and day filled in. Google Play services reads the text on the phone, and the picture never leaves it.
- **Wishlist:** save things you're thinking of buying, straight from the share sheet of any shopping app, and mark each one bought or skipped, with undo.
- **Saved chats:** share a ChatGPT, Claude, Gemini or other AI chat to keep its link with a title, a note and a reminder, and open it in its own app again.
- **Investments:** mutual funds and stocks, with amount invested, current value and gain or loss. Money put in comes off the account you pick without being an expense.
- **Accounts:** optional separate wallets with transfers between them; the sidebar list can be collapsed.
- **Home-screen widgets** (9 kinds):
  - Spent and quick add
  - Monthly budget, with a mark for today on the bar
  - Saved chats, each a tap away from its own app
  - Trip: countdown, your share and what friends owe
  - Today, next to the past week
  - Quick add, one tap for each category
  - Daily allowance
  - Next ticket: the next journey, stay or show
  - Next metro: the next trains on your usual ride

  They rearrange themselves when you resize them and refresh after every change. Settings → Widgets shows each one exactly as it will look.
- **Privacy mode:** one tap on the eye icon hides every amount in the app as `₹••••`.
- **App lock:** optionally require your fingerprint or the phone's screen lock (PIN, pattern or password) when the app opens. Turning it off asks for the same.
- **Hide what you don't use:** every section has a switch in Settings → Features.
- **Reminders:** an optional daily nudge to log your spends, and a catch-up list after three quiet days.

---

## How your data is kept

| What | Where |
|---|---|
| Expenses, categories, trips, bills, cards, watchlist, wishlist, investments | Room (SQLite) database on the phone, `just_track.db` |
| Settings and theme | SharedPreferences, `just_track_prefs` |
| 24-hour undo history | SharedPreferences, `just_track_undo` |
| Monthly settle-up entries | SharedPreferences, `just_track_recurring_ious` |
| Backups you export | JSON or CSV files that you choose where to save |
| Automatic backup | A JSON file in `Downloads/JustTrack/` |

- **Import** history from a CSV, including exports from Monefy and Wallet Manager.
- **Restore** a full JSON backup at any time.
- **Updates never delete data.** Every database change ships with an explicit migration; the database is currently version 17.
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

Each properties file needs `storeFile`, `storePassword`, `keyAlias` and `keyPassword`.

The version comes from git: `versionName` is the latest `v*` tag (plus the number of commits since it), and `versionCode` is the commit count, so every newer build installs over an older one.

---

## iPhone app

The iPhone app lives in `iosApp/`. It draws its own screens in SwiftUI and uses the same database and money logic as Android through the `shared` Kotlin module. Backups move between the two apps. It builds and passes its checks in a simulator, but hasn't been used on a real iPhone yet. See [iosApp/SETUP.md](iosApp/SETUP.md) for running it and [iosApp/README.md](iosApp/README.md) for the code. GitHub Actions builds and checks it on a Mac (`.github/workflows/ios.yml`).

---

## Releases

Push a tag such as `v1.2.0` and `.github/workflows/release.yml` runs the tests, builds the signed APK and publishes a GitHub Release. The release notes are the matching `## v1.2.0` section of [CHANGELOG.md](CHANGELOG.md), so add that section before tagging.

---

## Project layout

```
shared/src/                    Kotlin Multiplatform module, used by Android and iPhone
├── commonMain/                Database, repository, backups and all the money logic
├── androidMain/               Android database setup, migrations and encryption
├── androidHostTest/           Unit tests for the shared logic
└── iosMain/                   iPhone database setup

iosApp/                        SwiftUI iPhone app (XcodeGen project.yml)

website/index.html             Landing page: one static file, no scripts, fonts or trackers

app/src/main/kotlin/com/justtrack/app/
├── MainActivity.kt            Entry point: app lock, theme, launch intents
├── Navigation.kt              Screens and how they connect (Navigation 3)
├── data/
│   ├── TrackerRepositoryAndroid.kt  Android-only parts of the shared repository
│   ├── local/                 Preferences, undo journal, presets (the database itself is in shared/)
│   └── transfer/              CSV import, JSON/CSV backup, automatic backup
├── notifications/             Daily and bill reminders, boot and update re-scheduling
├── widget/                    The Glance home-screen widgets
└── ui/
    ├── TrackerViewModel.kt    Screen state built from the database and settings
    ├── home/  entry/  ledger/  insights/  trips/
    ├── subscriptions/  wishlist/  investments/  settings/
    ├── components/            Donut chart, home backgrounds, undo strip
    └── theme/                 Colour themes, typography, haptics
```

Logic tests are in `shared/src/androidHostTest/`; app tests are in `app/src/test/`. Run them all with:

```powershell
.\gradlew.bat testDebugUnitTest :shared:testAndroidHostTest --no-daemon
```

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

1. **Never use a destructive migration.** A schema change needs a version bump and an explicit `Migration(n, n + 1)` in `shared/src/androidMain/.../JustTrackDatabaseBuilder.kt`.
2. **Every amount shown on screen passes `masked = LocalPrivacyBlur.current`**, so privacy mode hides it.
3. **Do not add the `INTERNET` permission.**
4. **Do not rename category icon keys.** Saved categories and backups refer to them by name.
5. **Keep logic in `shared/`, where it can be tested and used by the iPhone app.** Prefer `commonMain`, and add a unit test when you change it.
6. **Every release gets a `CHANGELOG.md` section** before its tag is pushed; it becomes the release notes.

---

## More documentation

- [CHANGELOG.md](CHANGELOG.md): what changed in each release
- [AGENT.md](AGENT.md): engineering conventions and data-layer rules
- [iosApp/SETUP.md](iosApp/SETUP.md): building, running and testing the iPhone app
- [iosApp/README.md](iosApp/README.md): how the iPhone app is put together
- [DESIGN.md](DESIGN.md): design system, themes and screen structure
