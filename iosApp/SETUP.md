# Setting up the iPhone app

Everything needed to build just.track for iPhone, run it, move your Android data over and check that it works.

## 1. Set up the Mac

You need a Mac with Apple silicon (M1 or later). The simulator build doesn't run on Intel Macs.

1. Install **Xcode 16 or later** from the App Store. Open it once and let it install the iOS components.
2. Install [Homebrew](https://brew.sh), then:

   ```sh
   brew install xcodegen
   brew install --cask temurin@17
   ```

3. Install the Android SDK. The shared Kotlin code is built by Gradle, which needs it even for an iPhone build. The easiest way is to install Android Studio and open it once. Then create `local.properties` in the repository's root folder:

   ```
   sdk.dir=/Users/YOUR_NAME/Library/Android/sdk
   ```

4. Make the project and open it:

   ```sh
   cd iosApp
   xcodegen generate
   open JustTrack.xcodeproj
   ```

Run `xcodegen generate` again whenever a file is added or `project.yml` changes. The `.xcodeproj` is generated, so never edit it by hand.

## 2. Run it in the simulator

Choose the **JustTrack** scheme and an iPhone, then press Run. No Apple account is needed. The first build also compiles the shared Kotlin code and takes several minutes. Later ones are quick.

Debug builds accept launch arguments (Product, Scheme, Edit Scheme, Arguments):

| Arguments | What they do |
|---|---|
| `-demo YES` | Fills an empty app with sample data |
| `-demo YES -screen trips` | The same, then opens one screen: `home`, `entries`, `analysis`, `friends`, `entry`, `trips`, `trip`, `bills`, `wishlist`, `investments`, `accounts`, `categories`, `budgets`, `look`, `reminders`, `security`, `payments`, `backups` |
| `-selfcheck YES` | Tests the database, backups and splits, prints the results and quits |

`-demo` and `-selfcheck` write test data. Only use them in the simulator, never on a phone with real entries.

## 3. Run it on your iPhone

1. In Xcode, open Settings, Accounts, and add your Apple ID. A free one works for testing.
2. Create `iosApp/Local.xcconfig` with your team ID. Git ignores this file.

   ```
   DEVELOPMENT_TEAM = ABCDE12345
   ```

   With a free account, the ID is shown in Keychain Access: open your "Apple Development" certificate and read Organizational Unit. Choosing the team in Xcode also works, but `xcodegen generate` clears it.
3. If Xcode says the bundle identifier is taken, change all of these to names of your own:
   - `com.justtrack.app` and `com.justtrack.app.widget` (both `PRODUCT_BUNDLE_IDENTIFIER` lines) in `project.yml`
   - `group.com.justtrack.app`, twice in `project.yml` and once in `WidgetShared/WidgetData.swift`

   Run `xcodegen generate` again.
4. Connect the iPhone and allow **Developer Mode** (Settings, Privacy & Security). Choose it in Xcode and press Run.
5. The first time, trust the certificate on the iPhone: Settings, General, VPN & Device Management.

With a free Apple ID the app stops opening after 7 days. Press Run again to renew it, and your entries stay. Don't delete the app, because that deletes its data. TestFlight and the App Store need the paid Apple Developer Program.

## 4. Bring over your Android data

1. On Android: Settings, Data, export a JSON backup, with or without a password.
2. Get the file to the iPhone with iCloud Drive, Google Drive, a cable or email. A backup holds every entry you have, so prefer one with a password.
3. On the iPhone: **More, Backups, Restore a backup**, and choose the file.
4. Compare a few numbers with the Android app before relying on it: this month's total, each account's balance, and what one friend owes you.

Restoring **replaces** everything on the iPhone. If there were entries, a copy is saved first in Files, On My iPhone, just.track, Backups.

Backups go both ways. They hold entries, accounts, categories, trips, bills, the wishlist, investments and saved notes. They don't hold settings, themes, category budgets, reminders, monthly settle-ups or friends' payment details, so set those again.

## 5. Check each feature

**Entries**
- [ ] Add an expense with a note. It appears on Home and in Entries.
- [ ] Type a note you used before. Its category is suggested.
- [ ] Type `120+45` with "Sum keys above the number pad" turned on.
- [ ] Add an expense in another currency. The converted amount and the note are right.
- [ ] Edit an entry, then delete it. Deleting asks first.
- [ ] Move money between two accounts. Both balances change and spending doesn't.
- [ ] Search for a word, a person and an amount.
- [ ] Select several entries and move them into a trip.

**Home and analysis**
- [ ] Swipe the summary for earlier periods. Try day, week, month, year, all and custom dates.
- [ ] Switch between the three layouts.
- [ ] Open the month forecast and a category's last 6 months.
- [ ] Compare Analysis with Android for the same data.

**Friends and trips**
- [ ] Split an expense equally, then one with custom amounts.
- [ ] Add one a friend paid. Only your share counts as spending.
- [ ] Record part of a payment, undo it, then record all of it.
- [ ] Reopen a payment from the friend's screen.
- [ ] Add a monthly settle-up and a group gift.
- [ ] Make a trip with people, a budget and a savings goal.
- [ ] Send a trip to an Android phone and open one from it.
- [ ] Set up payment requests and scan the QR code with another phone.

**Bills, wishlist and investments**
- [ ] Add a bill, pay it, undo, skip it, undo.
- [ ] Add a bill due on the 31st and pay it twice. It returns to the 31st after a short month.
- [ ] Paste a product link in the wishlist, then mark it as bought.
- [ ] Add an investment and update its value.

**Privacy and backups**
- [ ] Hide amounts with the eye. Check the app switcher, the widget and bill reminders.
- [ ] Turn on app lock, leave the app and come back.
- [ ] Open a notification while the app is locked. Nothing shows until you unlock.
- [ ] Export with a password, restore it, then try a wrong password.
- [ ] Find the automatic backup in the Files app.

**Reminders and widgets** (need a real iPhone)
- [ ] Set a daily reminder a few minutes ahead.
- [ ] Add a bill with a reminder for tomorrow.
- [ ] Set a settle-up reminder for a friend.
- [ ] Add the Spent and Quick add widgets, and Spent on the lock screen. Tapping one opens the right entry.
- [ ] Check the widget after midnight. Today goes back to zero.

## 6. What has and hasn't been checked

GitHub Actions builds the app on a Mac for every change (`.github/workflows/ios.yml`). It then starts a simulator, runs the self-check, opens every screen and sheet with sample data and takes a picture of each. Open a run and download `screenshots` to see them.

**The self-check covers** saving and deleting entries, search, splits, settling and undoing, paying a bill, backups with and without a password, opening a backup that was locked on Android, trip files, category budgets, the keychain and the category icons.

**Not checked yet.** Nobody has used the app by hand or run it on a real iPhone.

- Signing, and the App Group the widget reads from
- Widgets on the home and lock screens
- Notifications arriving at the right time
- Face ID and the cover in the app switcher
- Opening trip files from Messages, WhatsApp or Mail
- Payment links opening UPI and other payment apps
- VoiceOver and very large text
- Speed with years of entries

## 7. Different from Android

| Feature | On the iPhone |
|---|---|
| Saved chats | TODO. Restoring an Android backup keeps them, and they go back to Android with the next one |
| Sharing a link to the wishlist from another app | Paste it in the wishlist's editor. TODO: a share extension |
| Importing Monefy and Wallet Manager CSV files | TODO. Import on Android, then move a backup over |
| Home layouts and backgrounds | 3 layouts, and one background that can be turned off |
| Widgets | 2 in place of 5, in the system's colours |
| Material You colours | Not on iOS. The other 15 themes are the same |
| Automatic backups | Weekly, when the app is opened, in the app's folder in Files |
| Monthly settle-ups | Added when the app is opened |
| Bill reminders | The next 20 bills, because iOS keeps at most 64 waiting notifications |
| Live Activity in the Dynamic Island | TODO |
