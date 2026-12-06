# just.track

**100% offline, privacy-first personal expense tracker for Android** — built with Kotlin, Jetpack Compose, Material 3, Room, and Jetpack Glance.

> **Zero `INTERNET` permission.** Your financial data never leaves your device.

---

## Features

- **Fast Quick-Entry Calculator (`1 2 3` Top Numpad)**
  - Built-in expression evaluator (`+`, `-`, `×`, `÷`, `=`), `÷2` quick bill split (automatically logs the other half to `Friends`), and **Smart Note Auto-Category** (typing `"biriyani"`, `"petrol"`, `"rapido"`, etc. highlights the matching category automatically).
- **Interactive Radial Donut & Expandable Ledger**
  - Switch between a customizable **Radial Ring** (8 / 10 / 12 slots) and **Compact Strip** mode.
  - Clean category-first and day-wise expandable ledger — see category totals at a glance and tap to inspect individual entries.
  - Smooth period swipe navigation (`Day`, `Week`, `Month`, `Year`, `All`) with a toggle to disable all animations for instant transitions.
- **Privacy Blur & Biometric Lock**
  - One-tap **Eye toggle** in the top bar masks all amounts (`₹••••`) across Home, Charts, Ledger, Search, Analytics, Trips, Settle-Up, and Investments.
  - Optional **Fingerprint / Biometric Lock** on app launch.
- **Trip Mode & Multi-Trip Tracker**
  - Create multiple active or past trips with date ranges, toggle **Trip Mode** so trip spends stay separate from your daily/monthly budget pace, view per-trip category breakdowns, and bulk-tag past payments.
- **Data Analysis & Category Heatmaps**
  - Multi-range analytics dashboard (`This Month`, `3M`, `6M`, `1Y`, `All`) with 6-month trend bars, weekday spend patterns, top repeated notes, and biggest single expenses.
  - Tap any category for a **6-month sparkline** vs. average and an interactive **daily spend calendar heatmap**.
- **Friend Settle-Up Tracker**
  - Automatically pairs `Person` vs `Person(recieve)` (e.g., `Sourav` / `Friends`) into clean `"Owes you"` / `"All settled"` cards without needing external apps.
- **Investments Portfolio**
  - Track **Mutual Funds** and **Stocks** (invested vs. current value & gain/loss %) in a dedicated section separate from daily expenses.
- **Total Customizability & Home-Screen Widget**
  - **12 Material 3 themes** with System / Light / Dark modes, visual **drag-and-drop category reordering**, **75+ searchable Material Rounded icons**, real **Vibrator-backed UI Haptics**, and a configurable **Jetpack Glance home-screen widget**.
- **Offline Backups**
  - Import CSV history and export/restore full **JSON** or **CSV** backups locally.

---

## Tech Stack

- **UI:** Jetpack Compose, Material 3, Navigation 3 (`NavDisplay`)
- **Local Storage:** Room (SQLite, `version = 4` with explicit non-destructive migrations) + `SharedPreferences`
- **Widget:** Jetpack Glance (`MonefyWidget` / `MonefyWidgetReceiver`)
- **Security:** `androidx.biometric` + zero network permissions

---

## Build & Run

Set `JAVA_HOME` to JDK 17, then run unit tests and assemble the debug APK:

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

Install onto a connected Android device via ADB:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.justtrack.app/.MainActivity
```

---

## Documentation

- [DESIGN.md](DESIGN.md) — Design system, 12 themes, navigation, and screen architecture
- [AGENT.md](AGENT.md) — Engineering conventions, Room invariants, and build commands
