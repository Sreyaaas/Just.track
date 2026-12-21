# DESIGN.md: design system and screens

How just.track looks and how its screens fit together. For the code side, see [AGENT.md](AGENT.md).

---

## 1. Principles

These are the rules every screen follows. When a new screen breaks one, the screen changes, not the rule.

- **Two taps to log.** The entry sheet opens with the keypad ready, and the category guess comes from the note.
- **One screen for the month.** Home answers "how much, on what, and can I still spend" without scrolling.
- **Everything links up.** A trip's spends land in Settle up, a metro ride tops down its card, an FD's interest shows in Investments, a ticket opens its trip. A new feature reads from and writes to what's already there instead of keeping its own island of data.
- **Fully offline and private.** No internet permission, no servers, no hosted pages, no accounts, no analytics. Sharing between phones goes over NFC, Bluetooth or a file. One tap hides every amount.
- **Plain words.** Short factual labels ("Pay", "Skip this cycle", "2 days late"). No exclamation marks, no marketing lines, no jargon ("SIP" is fine, "instrument" is not). Say what happens: "Nothing is logged until you approve it".
- **Words fit the thing.** A book is *read*, a game is *played*, a show is *watched*; a recurring deposit has *instalments*, a mutual fund a *SIP*. No generic wording shared across kinds.
- **Specific forms, not generic ones.** Each kind of thing gets the fields it really has (an FD: rate, tenure, maturity; a recharge: operator, number, validity, data a day), and works out what it can (maturity amount, next recharge) so the user types less.
- **Real logos, always.** Every brand, shop, app, bank, operator or AI shows its real logo (a PNG or vector in `res/drawable`, or the installed app's own icon). Never a letter tile. A generic icon is only for "something we don't know" (a category icon, a receipt), never for a known brand.
- **Calm by default, yours to change.** Plain layout and soft colours out of the box. Themes, layouts, backgrounds and ring icons can all be changed in Settings.
- **Quiet placement.** Rarely used switches live in the page they belong to, not at the top of Settings. Things you'd otherwise forget (On me, pinned lists) sit as small pills on Home, never in the title bar.
- **Look first, then change.** Tapping an entry in a list opens a small peek card (what it is, with its main actions such as Mark paid or Undo) before any editor. Editing is one more tap.
- **Undo instead of asking.** Quick actions (paid, settled, skipped) happen at once with an Undo; only deleting real data asks first.
- **Personal build first.** New sections are tried on the personal build behind `Experiments`/`PERSONAL_ONLY` before they go to main.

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

## 4. Motion and feel

- **Period swipe** works like a pager. Content follows the finger 1:1, with rubber-band resistance where there's nothing further (future periods). Past the threshold or after a fling, the page slides out with the fling's speed, and the next period glides in from the other side. Below the threshold it springs back.
- **The donut stays on screen** across period changes. Slices morph with springs, and the ring rotates smoothly to its new alignment. The intro sweep plays only on first show.
- **Fades over scales.** Scaling text shimmers, so transitions use alpha and translation only.
- **Moments, not spinners.** Things that happen between two phones (Tap to sync over NFC or Bluetooth) play a full-screen moment: the screen dims, light pours from the top edge, a ring rolls down and the trip card lands. It always runs about 2 seconds (`TAP_MOMENT_MILLIS`), even when the data is faster, so it feels deliberate.
- **Haptics carry meaning** (`TapFeel`, respecting `LocalHapticsEnabled`): light ticks as something gets closer, one firm knock when two phones meet, a double tap when it lands. Buttons and the keypad get a short click; nothing buzzes for decoration.

---

## 5. Building blocks

New sections are built from `ui/sections/SectionKit.kt` so they look like one app:

| Piece | Use |
|---|---|
| `SectionPage` | Page with title, back, one add button and a snackbar |
| `GroupTitle` | Small bold heading above a group of cards |
| `ItemCard` / `Surface` with `RoundedCornerShape(18–20.dp)` on `surfaceContainerLow` | A row card |
| `EditorSheet` | Full-height bottom sheet for adding or editing, Save at the bottom |
| `Field`, `FieldLabel`, `DayField`, `OnOff`, `Choices` | Form parts; `DayField` takes quick picks ("1 year", "Next month") |
| `SmallButton` | The in-card action (filled for the main one, outlined for the rest) |
| `EmptyNote` | Icon, one-line title and one sentence on what to do |
| `Headline` | Big number at the top of a section with a line or two under it |

- **Shapes:** 14–20 dp rounded corners on cards, 16 dp on main buttons, circles for avatars and steps.
- **Numbers:** amounts are bold and right-aligned; `tnum` figures in lists so columns line up.
- **Steps:** a how-to is a numbered track (dot, line, step), each step holding its own buttons, not a paragraph of instructions.
- **Logos:** `BrandLogoImage(brandLogoFor(name))` for shops and brands, `AiAppLogo` for AIs, `InstalledIcon` for an app that's on the phone.

### Show mode
Settings › Reminders & lock › Show mode opens the app on sample data to show a friend, with yours kept out of sight (separate files, prefs and database under a `demo` prefix). A thin coloured frame round the screen is the only sign. Sample data has something in every section. Anything that needs a second phone (Tap to sync) gets a **Play the tap** button so the moment can be shown on one phone.

---

## 6. Screens

Single activity, Navigation 3. Sections can each be turned on or off (`Feature`): Trips, Settle up, Bills & subscriptions, Cards & coupons, Wishlist, Investments, Saved chats, Watchlist, Tickets, Trend & Heatmap; on the personal build also Lists, Places, Side income and On me.

### 6.1 Home (`ui/home/HomeScreen.kt`)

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

### 6.2 Quick entry sheet (`ui/entry/QuickEntrySheet.kt`)

- **Keypad:** `1 2 3 ÷` / `4 5 6 ×` / `7 8 9 −` / `. 0 = +`, with live results.
- **Note:** suggests a category and saved items as you type.
- **Chips:** date, account (when accounts are on), trip tag, currency, **Split**.
- **Split panel** (opens under the chips):
  - **Who:** chips of people already in Settle-Up, plus a field to add a new name. Any number of people. You are always counted.
  - **Who paid:** "I paid" (default) or one of the friends.
  - **How:** Equal (default), or Custom with an amount per person and a live "left to assign" line.
  - With a trip tag set, the trip's own split flow is used instead.
- **Bill payment banner:** when opened from Subscriptions, a line at the top says which bill is being paid and when the next one is due. Every field stays editable.

### 6.3 Analytics (`ui/insights/AnalyticsScreen.kt`)

- Ranges: This Month, 3M, 6M, 1Y, All, a chosen month or year, Custom.
- Monthly trend, spend by weekday, category bars, notes you repeat most, biggest expenses.
- Tapping a category opens the **category insights sheet**: 6-month bars against the average and a daily calendar heatmap.

### 6.4 Friend Settle-Up (`ui/insights/CategoryInsightsAndSettleUp.kt`)

- **Top:** what friends owe you and what you owe, each with how many friends.
- **List:** calm rows, one per friend, grouped under *Owe you*, *You owe* and *Settled* in one card per group (rounded only at its ends). A row is the friend's round initial, their name, what it's for, and the amount in income or expense colour. No buttons on the list.
- **A friend, opened:** a sheet with their big amount, Ask / Settle / Remind, and every entry by month, each with Ask, Settle or Undo. Archive sits at the bottom.

- One card per person: "Owes you", "You owe" or "All settled", expandable to the entries behind it.
- Settle all at once, or one entry at a time.
- **Last 24 hours** strip (`RecentUndoStrip`): each settle-up with its amount, time left and an **Undo** button. It survives closing the app.

### 6.4b Watchlist: Ask an AI

Under the title, a card: pick ChatGPT, Claude or Gemini and the prompt goes straight in with the name (nothing to copy). The AI answers in plain `Key: value` lines; *Paste its answer* fills the kind, year, creator, length, seasons, cast, where to watch, synopsis, scores, age rating, vibe, similar titles, awards and a fun fact. The details live under *More about it* in the editor; on the detail page they show as a fact strip, genre and vibe chips, score tiles, and the fun fact on a tinted card.

### 6.5 Trips (`ui/trips/`)

**List (`TripsScreen.kt`):**
- Stat tiles on top: trips, your share across all of them, and what's still to collect.
- Trips grouped under *Coming up*, *This year*, then each earlier year.
- Each trip is a **postcard**: a cover in two colours from its name (the same trip always gets the same cover) with faint rings, the name and dates in white, a status chip ("In 4 days", "Day 2 of 5") and friends' avatars; the money, budget bar and actions sit underneath.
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

### 6.6 Subscriptions & Bills (`ui/subscriptions/SubscriptionsScreen.kt`)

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

### 6.7 Wishlist (`ui/wishlist/WishlistScreen.kt`)
Items sorted by priority, with price, link and note. Links shared from shopping apps land here. Each item can be marked bought or skipped.

### 6.8 Investments (`ui/investments/InvestmentsScreen.kt`)
Mutual funds, stocks and IPOs as big tiles; fixed and recurring deposits, PPF, EPF/VPF, NPS, gold, bonds and crypto as chips. Each kind asks only for what it has:
- **FD / RD:** rate, tenure chips or a maturity date, and the maturity amount worked out as you type (quarterly compounding). Its worth grows by itself up to maturity; an RD's instalment goes in like a SIP and stops at maturity.
- **PPF / EPF:** rate pre-filled with the current government rate; PPF gets a 15-year lock-in.
- **Market kinds:** where it's held (Kite, Groww… with logos) and worth now, updated by hand.

Kept apart from spending totals.

### 6.9 Settings (`ui/settings/SettingsAndImportScreen.kt`)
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

### 6.10 Scan a bill (`ui/bills/`)
Two tabs, **Log a bill** and **Split with friends**, with the same top: a paper-slip preview with a torn edge showing what you'll get, then a three-step track (pick an AI by its logo, send the photo, paste its answer). Below it, tiles for bills waiting and what was logged this month, then the drafts, each with the shop's real logo.

---

## 7. Widgets (`widget/JustTrackWidget.kt`)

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
