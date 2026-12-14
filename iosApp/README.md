# just.track for iPhone

The iPhone app shares its database, money rules and backup format with Android through the `shared` Kotlin module, and draws its own screens in SwiftUI.

- [SETUP.md](SETUP.md): building it, running it on an iPhone, moving Android data over, a test checklist and what hasn't been checked yet
- [MAC-AGENT.md](MAC-AGENT.md): the brief to give an AI agent on a Mac: build it, then what to add to catch up with Android
- [../AGENT.md](../AGENT.md): the rules for changing the code

## Layout

```
project.yml        XcodeGen: targets, permissions, link and file types
JustTrack/
├── App/           Launch, AppModel (the one link to the shared Tracker), lock, notifications, backups, sample data, self-check
├── Design/        Themes, icons, typed amounts, shared controls
├── Home/ Entry/ Ledger/ Analysis/ Friends/ Trips/ Bills/ Lists/ Settings/
Widget/            Spent and Quick add widgets
WidgetShared/      The small file the app writes and the widgets read
```

## How it works

- `AppModel` holds one `LedgerSnapshot` from the shared `Tracker.watch`. Screens read it and pass it to the shared `Screens`, `MonthView`, `Splits` and `Texts` helpers, so the sums are the same code as on Android.
- Every write goes through a `Tracker` function inside `AppModel.run` or `act`, which shows any error.
- Settings are in `UserDefaults` through `Prefs`. The database is in Application Support, where the Files app can't see it.
- The widgets never open the database. The app writes already formatted amounts for them.

## Without a Mac

`.github/workflows/ios.yml` builds the app, runs the self-check in a simulator and saves a picture of each screen with the run.
