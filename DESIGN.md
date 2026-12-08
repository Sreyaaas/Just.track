# DESIGN.md: design system and screens

How just.track looks and how its screens fit together. For the code side, see [AGENT.md](AGENT.md).

---

## 1. Principles

- **Two taps to log.** The entry sheet opens with the keypad ready, and the category guess comes from the note.
- **One screen for the month.** Home answers "how much, on what, and can I still spend" without scrolling.
- **Calm by default, yours to change.** Plain layout and soft colours out of the box. Themes, layouts, backgrounds and ring icons can all be changed in Settings.
- **Private.** Offline only. One tap hides every amount.
- **Plain words.** Short factual labels ("Pay", "Skip this cycle", "2 days late"). No exclamation marks or marketing lines.

---

## 2. Brand

- **Name:** `just.track`, always lower case with the dot.
- **Icon:** adaptive squircle in dark emerald-teal (`#0F3D3E` → `#006E5C`) with a mint upward ring and accent dot (`#38D399`).

---

## 3. Colour and theme

Defined in `ui/theme/Color.kt` and `ui/theme/Theme.kt`, chosen in Settings → Customize.

### Themes
16 themes (`AppThemeStyle`), each with a light and a dark scheme:

| Theme | Feel |
|---|---|
| Material You | Wallpaper colours (Android 12+) |
| just.track Core | Emerald and coral on a clean canvas (default) |
| AMOLED Black | Pure black for OLED screens |
| Midnight Indigo | Deep slate and violet-blue |
| Forest Mint | Sage and green |
| Sunset Amber | Terracotta and amber |
| Ocean Teal | Aqua and sea slate |
| Rose Quartz | Blush rose and berry |
| Cyber Lavender | Violet and iris |
| Warm Espresso | Mocha and cream |
| Nordic Frost | Ice blue and cool slate |
| Gold & Obsidian | Champagne gold on near-black |
| Cherry Blossom | Soft pink with deep cherry |
| Graphite | Neutral greys with one blue accent |
| Tropical Lime | Bright lime with deep teal |
| Royal Plum | Plum with gold |

Appearance mode (`ThemeAppearanceMode`): **System**, **Light** or **Dark**.

### Semantic colours
`LocalTrackerColors` adds colours Material 3 doesn't have:
- `expense`, `expenseContainer`, `onExpenseContainer`: red-coral family.
- `income`, `incomeContainer`, `onIncomeContainer`: green family.

Expenses are shown in the expense colour with no minus sign. Income uses the income colour, with `+` where direction matters (settle-ups, transfers).

Each category has its own colour, used for its donut slice, ring icon, bars and chips.

### Privacy mask
The eye icon in the Home top bar toggles `LocalPrivacyBlur`. When it is on, every amount reads `₹••••`. This covers Home, the donut, ledger, search, analytics, Settle-Up, trips, subscriptions, wishlist, investments, the undo strip and trip share text. Widgets have their own mask setting.

### Other composition locals
- `LocalAnimationsEnabled`: when off, period changes and transitions are instant.
- `LocalHapticsEnabled`: keypad, button and drag feedback.

---

## 4. Motion

- **Period swipe** works like a pager. Content follows the finger 1:1, with rubber-band resistance where there's nothing further (future periods). Past the threshold or after a fling, the page slides out with the fling's speed, and the next period glides in from the other side. Below the threshold it springs back.
- **The donut stays on screen** across period changes. Slices morph with springs, and the ring rotates smoothly to its new alignment. The intro sweep plays only on first show.
- **Fades over scales.** Scaling text shimmers, so transitions use alpha and translation only.

---

## 5. Screens

Single activity. Navigation 3 routes: Main, Analytics, Trips, TripDetail, SettleUp, Subscriptions, Wishlist, Investments, Settings.

### 5.1 Home (`ui/home/HomeScreen.kt`)

**Top bar:** drawer button, `just.track` with the current period below it, privacy eye, search and `+`.

**Period:** swipe left or right to move by one period. The period can't go past today.

**Layouts** (`MainLayoutStyle`):
- **Classic Ring:** donut with category icons around it.
- **Pie + Recent:** smaller donut with recent entries below.
- **Category Bars:** ranked bars with a short summary.
- **Minimal Cards:** overview cards and recent entries.
- **Daily Timeline:** day-by-day feed with category pills.

**Donut (`ui/components/RadialDonutChart.kt`):**
- Slices start at 12 o'clock in category order. The ring has 6 to 12 icon slots.
- `RingAlignment` rotates the donut and nudges the icons so each slice sits beside its own icon. Big slices are placed most accurately. Icons always keep at least 0.8 of a slot apart.
- The centre shows the period total, or the tapped slice's category. A pace pill shows the safe daily spend for the rest of the month (hidden in Trip Mode).
- Optional % labels under ring icons and an optional strip of category pills below the chart.

**Backgrounds** (`HomeBackdropStyle`, `ui/components/HomeBackdrop.kt`): Plain, **Aurora** (default), Spend Glow, Orbit Rings, Dot Grid, Soft Waves. Intensity: Subtle, Balanced, Vivid. Background animation can be turned off on its own.

**Ledger (`ui/ledger/TransactionsView.kt`):** grouped by category (default) or by day. A group shows icon, name, count and total, and expands to its entries.

**Drawer:**
1. **Interval:** one row of chips: Day, Week, Month, Year, All, Custom. Only the current one is highlighted.
2. **Accounts** (only when multiple accounts are on): All Accounts, each account, Transfer Between Accounts.
3. Spend Analysis
4. Trips (shows the active trip's name)
5. Investments (MF & Stocks)
6. Wishlist
7. Friend Settle-Up
8. Subscriptions & Bills (when turned on)
9. Themes, Categories & Backup (Settings)

### 5.2 Quick entry sheet (`ui/entry/QuickEntrySheet.kt`)

- **Keypad:** `1 2 3 ÷` / `4 5 6 ×` / `7 8 9 −` / `. 0 = +`, with live results.
- **Note:** suggests a category and saved items as you type.
- **Chips:** date, account (when accounts are on), trip tag, currency, **Split**.
- **Split panel** (opens under the chips):
  - **Who:** chips of people already in Settle-Up, plus a field to add a new name. Any number of people. You are always counted.
  - **Who paid:** "I paid" (default) or one of the friends.
  - **How:** Equal (default), or Custom with an amount per person and a live "left to assign" line.
  - With a trip tag set, the trip's own split flow is used instead.
- **Bill payment banner:** when opened from Subscriptions, a line at the top says which bill is being paid and when the next one is due. Every field stays editable.

### 5.3 Analytics (`ui/insights/AnalyticsScreen.kt`)

- Ranges: This Month, 3M, 6M, 1Y, All, a chosen month or year, Custom.
- Monthly trend, spend by weekday, category bars, notes you repeat most, biggest expenses.
- Tapping a category opens the **category insights sheet**: 6-month bars against the average and a daily calendar heatmap.

### 5.4 Friend Settle-Up (`ui/insights/CategoryInsightsAndSettleUp.kt`)

- One card per person: "Owes you", "You owe" or "All settled", expandable to the entries behind it.
- Settle all at once, or one entry at a time.
- **Last 24 hours** strip (`RecentUndoStrip`): each settle-up with its amount, time left and an **Undo** button. It survives closing the app.

### 5.5 Trips (`ui/trips/`)

**List (`TripsScreen.kt`):**
- The active trip is a **hero card**: name, dates, day count, your spend, owed to you, member avatars (initial circles), and Log / Open / End buttons.
- Past trips are compact cards with a category colour bar, total and date range.

**Detail (`TripDetailScreen.kt`):**
Three tabs: **Overview**, **Expenses** and **Members**.
- **Overview:** totals, your share, daily average and category breakdown.
- **Expenses:** grouped **By day** (default) or **By category**, with sort and date filters.
  - By day is a timeline. A small daily bar chart sits at the top, and tapping a bar jumps to that day.
  - Sticky headers read "Day 2 · Sat 13 Dec · ₹3,240".
  - Entries outside the trip dates go under "Before trip" or "Undated".
- **Members:** balance per person, with settle-up actions.
- **Share** (top bar): plain-text summary through the Android share sheet. It includes totals, each day's spend, categories and the fewest payments to settle everyone. Amounts are masked when privacy mode is on.

### 5.6 Subscriptions & Bills (`ui/subscriptions/SubscriptionsScreen.kt`)

- **Header:** monthly cost (large), yearly cost and active count, plus a 30-day strip with a dot on every renewal day.
- **Filters:** All, Subscriptions, Bills.
- **Groups:** Overdue (red accent), Due this week, Later this month, Upcoming, Paused (collapsed).
- **Bill card:**
  - Tinted category icon, name, cycle badge and amount.
  - Countdown ("in 3 days", "today", "2 days late") and a bar showing how far through the cycle it is.
  - **Pay** button, which opens the pre-filled entry sheet.
  - Menu: Edit, Skip this cycle, Pause/Resume, Delete.
- **Swipe:** right to pay, left to skip.
- **Editor:** full-height bottom sheet with Kind, Name, Amount and cycle, Next due, Reminder, Category and Notes. When adding, a Popular row (Netflix, Spotify, Rent, Wi-Fi, Phone) fills in the name and a likely category. Delete is at the bottom and asks first.
- **Last 24 hours** strip: payments and skips, each with Undo.
- One FAB to add.

### 5.7 Wishlist (`ui/wishlist/WishlistScreen.kt`)
Items sorted by priority, with price, link and note. Links shared from shopping apps land here. Each item can be marked bought or skipped.

### 5.8 Investments (`ui/investments/InvestmentsScreen.kt`)
Mutual funds and stocks, with amount invested, current value and gain or loss. Kept apart from spending totals.

### 5.9 Settings (`ui/settings/SettingsAndImportScreen.kt`)
Four tabs:

- **Customize:**
  - Appearance & Theme: theme grid, appearance mode.
  - Interface Style: home layout, home background, intensity, animate background.
  - Main Screen & Behaviour: animations, haptics, ring icon count, % on ring, category strip, ledger default, startup period, suggest category from note.
  - Budgets, Currency & Life Hours: monthly pace target, default currency, monthly income and hours (cost in hours of work), leave rent and outliers out of averages.
  - Reminders & Security: daily reminders, bill renewal alerts, app lock (fingerprint or the phone's screen lock).
  - App & Updates: multiple accounts, Subscriptions & Bills in the menu.
- **Categories:** drag-to-reorder grid. The editor sheet has a live preview, colour swatches, a searchable icon catalogue, pin to widget, 6-month trend, archive and delete.
- **Widget:** style, metric, period and mask (see below).
- **Data:** CSV import (Monefy, Wallet Manager), JSON backup and restore, CSV export, auto-backup to `Downloads/JustTrack/`, accounts.

---

## 6. Widgets (`widget/JustTrackWidget.kt`)

Five Glance widgets, all built on `SnapshotGlanceWidget`:

| Widget | Shows |
|---|---|
| Quick add | Totals for the chosen metric, with + and − buttons |
| Daily pace | Safe-to-spend per day against the monthly target |
| Category shortcuts | Pinned categories that open a pre-set entry |
| Today's spend | What was spent today |
| Budget bar | Month's spend as a bar against the budget |

- **Styles** (`WidgetStyle`): Classic Card, Material Tinted, AMOLED Dark, Translucent, Compact Bar.
- **Metrics** (`WidgetDisplayMetric`): Spent & Received, Spent Only, Net Balance, Daily Pace & Budget.
- Corners are rounded on every Android version. Totals never include future-dated entries. Every widget refreshes after any change in the app.
