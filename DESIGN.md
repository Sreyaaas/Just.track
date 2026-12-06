# just.track — Design System & Product Specification

`just.track` is a 100% offline, privacy-first personal expense tracker for Android built with Jetpack Compose and Material 3. Zero `INTERNET` permissions, zero telemetry, zero Monefy legacy branding.

---

## 1. Brand & Identity

- **App Name:** `just.track`
- **Logo:** Adaptive Material icon featuring a dark emerald-teal squircle (`#0F3D3E` / `#006E5C`) with a bright mint-lime upward-tracking ring & accent dot (`#38D399`).
- **Core Philosophy:** Fast 2-tap logging, calm visual hierarchy, total customizability, and strict offline privacy.

---

## 2. Color & Theme Architecture

Implemented in `app/src/main/kotlin/com/justtrack/app/ui/theme/Theme.kt`.

### 12 Curated Material 3 Themes
Each theme supports **System / Light / Dark** appearance modes (`ThemeAppearanceMode`) and exposes semantic `TrackerColors` via `LocalTrackerColors`:
- `expense` / `expenseContainer` / `onExpenseContainer`
- `income` / `incomeContainer` / `onIncomeContainer`

Available `AppThemeStyle` presets:
1. **Emerald Mint** (Default brand palette)
2. **Midnight Slate**
3. **Warm Terracotta**
4. **Ocean Cobalt**
5. **Nordic Sage**
6. **Velvet Plum**
7. **Amber Gold**
8. **Rose Quartz**
9. **Cyber Teal**
10. **Monochrome Ink**
11. **Espresso Roast**
12. **Aurora Violet**

### Semantic Amount Display
- **Expenses:** Colored in `trackerColors.expense` (red-coral) without a `-` sign prefix, keeping numbers clean and scannable.
- **Income:** Colored in `trackerColors.income` (emerald-green) with `+` prefix where helpful (e.g., settle-ups).
- **Privacy Blur (`LocalPrivacyBlur`):** Toggled directly from the Home top bar eye icon (`Visibility` / `VisibilityOff`). When enabled, `MoneyFormat.format(..., masked = true)` and `MoneyFormat.formatCompact(..., masked = true)` render `₹••••` across Home, Donut Chart, Ledger, Global Search, Analytics, Category Insights, Settle-Up, Trips, and Investments.

---

## 3. Navigation & Screen Architecture

Single-activity Compose app using Navigation 3 (`NavDisplay`) in `Navigation.kt`:

1. **Home (`HomeScreen.kt`)**
   - **Top Bar:** Drawer (`☰`), `just.track` title + active period subtitle, **Privacy Blur** eye toggle, **Global Search** button, and **Quick Add (`+`)** button.
   - **Period Selector:** `Day` / `Week` / `Month` / `Year` / `All` with `‹` / `›` navigation and horizontal swipe gestures (smoothly animated when `LocalAnimationsEnabled.current == true`, instant when disabled).
   - **Interactive Donut Breakdown (`RadialDonutChart.kt`):**
     - Supports **Radial Ring Mode** (customizable 8/10/12 slots around the donut) and **Compact Strip Mode**.
     - Center readout displays active period total (or selected category slice) and Monthly Pace pill (hidden/unweighted during Trip Mode).
   - **Expandable Category-First Ledger (`TransactionsView.kt`):**
     - Groups transactions by **Category** (or **Day**) cleanly — showing only category icon, name, entry count, and total at rest; tapping expands individual entries inline.
   - **Sidebar Drawer (`☰`):** Quick navigation to **Analytics**, **Trips**, **Investments**, **Friend Settle-Up**, and **Settings** (Accounts UI intentionally omitted to keep navigation distraction-free).

2. **Quick Entry Sheet (`QuickEntrySheet.kt`)**
   - **Calculator Numpad (`1 2 3` on top):** `1 2 3 ÷`, `4 5 6 ×`, `7 8 9 -`, `. 0 = +` with live expression evaluation (`CalculatorEngine`).
   - **Quick Bill Split (`÷2`):** Halves the entered amount and optionally logs the other half to `Friends`.
   - **Smart Note Auto-Category:** Typing keywords like `"biriyani"`, `"petrol"`, `"rapido"` automatically highlights matching categories (`Food`, `Petrol`, `Transport`).
   - **Chips:** Date picker, `÷2` split, and **Trip Tag** selector (synced with `TripEntity` list, excluding trip expenses from daily budget pace).
   - **Haptics:** Controlled globally by `LocalHapticsEnabled`.

3. **Data Analysis (`AnalyticsScreen.kt`) & Category Insights (`CategoryInsightsAndSettleUp.kt`)**
   - Multi-range spend summary (`This Month`, `3M`, `6M`, `1Y`, `All`), 6-month trend bars, weekday spend pattern, category breakdown bars, top repeated notes, and biggest single expenses.
   - Tapping any category opens `CategoryInsightsSheet` with a 6-month bar sparkline ("vs 6-month average") and interactive **daily spend calendar heatmap** (tapping a month switches the heatmap; tapping a day shows that day's spend).

4. **Trips (`TripsScreen.kt`)**
   - Create/edit multiple trips (active or past) with optional date ranges, toggle Trip Mode on/off, view per-trip category breakdowns, and bulk-tag past transactions into any trip.

5. **Friend Settle-Up (`CategoryInsightsAndSettleUp.kt`)**
   - Automatically pairs `Sourav` vs `Sourav(recieve)` and `Friends` vs `Friends(recieve)` into clean `"Owes you"` / `"All settled"` cards with expandable entry history.

6. **Investments (`InvestmentsScreen.kt`)**
   - Separate portfolio tracker for **Mutual Funds** and **Stocks** (invested vs current value, gain/loss %) kept strictly separate from daily expense totals.

7. **Settings (`SettingsAndImportScreen.kt`)**
   - **Customize:** 12 themes, Light/Dark/System, Animations toggle, Haptics toggle, Biometric Fingerprint Lock toggle, Chart ring slots, Smart Note toggle, Default Period, Currency.
   - **Categories:** Visual drag-and-drop grid reordering (`detectDragGesturesAfterLongPress`) + **Spacious Category Editor (`ModalBottomSheet`)** with live preview badge, color swatches, searchable 75+ Material Rounded icon catalog (`CategoryIconCatalog`), Pin-to-Widget, 6m Trend shortcut, Archive, and Delete.
   - **Widget:** Configure period, metric (Spent / Net / Balance), privacy mask, and 4 visual styles (`Compact`, `Donut`, `Categories`, `Minimal`).
   - **Data:** Offline CSV import, JSON backup/restore, and CSV export.

8. **Home-Screen Widget (`MonefyWidget.kt`)**
   - Built with Jetpack Glance; displays `"just.track • <Period>"` header, configured metric, and optional pinned category bars.
