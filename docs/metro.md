# Metro rides and maps

Status: **personal build only** (`Experiments.METRO_ROUTES`, which follows `Experiments.PERSONAL`). Built on the `metro` branch, made from `personal`.

## What it does

- **From → To on a metro ride.** When an expense is a metro ride, the entry sheet shows one extra row, `From ▸ To ⇄`. A ride counts as a metro ride when Via is "metro", or when the metro card is ticked and no other Via is picked. Nothing changes for any other expense.
  - The note fills it in: "metro to seetharampalya", "majestic to mg road", "indiranagar → majestic", "from indiranagar". If the note only says where to, From becomes the station you usually start from at that time of day. Once you pick a station by hand, the note stops changing them.
  - Each field opens a station picker with search, a city switch, and "Yours" first. Every station shows dots in its lines' colours.
  - Routes you ride often show as up to 3 one-tap chips above the row. A route and its way back count as one. A chip comes the way you usually go at this time of day, or the way back if you already went out on it today.
  - Below the row: "9 stops · about 18 min · change at Majestic". Tap it to open the route.
  - **Fare:** when the amount is still empty, a route you've ridden fills in what it usually cost (the most common of your last 10 rides between those two stations, either way). Nothing comes from fare tables.
  - Only rides with both stations are saved with a route.
- **Metro map.** A metro card whose design is Namma Metro, Mumbai Metro or Delhi Metro gets a **Map** button on Cards. The map screen has:
  - a city switch and station search: tap one station, then a second, to get a route
  - "Your rides": your top routes and this month's rides and spend
  - each line with its colour, ends, station count, first and last train, and how often trains run
  - a line opens as a vertical strip: coloured line, a dot at each stop, a ring at each interchange showing the other lines' dots, and any branches below
  - a route shows each leg with "towards …", "Change to the Green Line at Majestic", the stops along the way, a rough time, and how often you've ridden it

Everything is offline. There are no live train times; timings are typical weekday values.

## Code

| Piece | File |
|---|---|
| Network model, station search, route finding (Dijkstra on station×line, 2 min a stop, 6 min a change) | `shared/.../domain/Metro.kt` |
| Reading the note (`MetroNote`), your habits: routes, usual start, usual fare (`MetroHabits`) | `shared/.../domain/MetroRides.kt` |
| Stored stations: `TransactionEntity.fromStop` / `toStop`, as `"city:station-id"` (`Metro.stopKey`) | `Entities.kt`, migration 35→36 in `Migrations.kt`, backups in `JsonBackupManager.kt` |
| Loading the bundled files | `app/.../ui/metro/MetroData.kt` |
| The entry-sheet row and station picker | `app/.../ui/metro/MetroOnEntry.kt`, used in `QuickEntrySheet.kt` |
| Map and route screen | `app/.../ui/metro/MetroScreen.kt`, `MetroPage` in `NavigationKeys.kt` |
| Tests | `shared/src/androidHostTest/.../MetroTest.kt`, plus the stop columns in `DatabaseUpgradeTest` |

Trip sharing (`TripSplitCodec`) doesn't carry stations.

## Data files

`app/src/main/assets/metro/<city>.json`, one per city. Only sections open to passengers go in.

```json
{
  "city": "bengaluru", "name": "Bengaluru", "operator": "BMRCL", "asOf": "2026-12-20",
  "sources": ["https://…"],
  "lines": [
    {"id": "purple", "name": "Purple Line", "color": "#8E44AD", "status": "open",
     "firstTrain": "05:00", "lastTrain": "23:05", "peakEveryMin": 5, "offPeakEveryMin": 10,
     "segments": [["challaghatta", "…", "whitefield"]], "note": "…"}
  ],
  "walks": [{"from": "dn-nagar", "to": "andheri-west", "minutes": 5}],
  "stations": [{"id": "majestic", "name": "Majestic", "aka": ["Kempegowda", "KBS"]}]
}
```

Rules, which `MetroTest` checks:
- a station shared by two lines is listed **once** and appears in both lines' `segments`; that's how interchanges are found
- a branch is an extra segment that starts at the junction station
- a ring or loop ends on a station it already passed (Delhi's Pink Line, Gurugram's Rapid Metro)
- `walks` join separate stations a short walk apart (footbridges, skywalks); routes use them and say "Walk to …"
- every station id exists, and no stop repeats within a segment
- every station can reach the rest of its line, and the main network hangs together. The one exception is Mumbai's Line 2B, which isn't joined to the rest yet.
- unknown timings are `null`, never guessed

Station ids are what entries keep. **Never rename or remove an id** that has shipped: add the new name to `aka` instead.

### As of 2026-12-20

- **Bengaluru (88 stations):**
  - Purple (37), Green (32), Yellow (16)
  - Pink: Kalena Agrahara – S G Palya/Tavarekere only (6), opened 14 Nov 2026
  - Interchanges: Majestic (Purple/Green), RV Road (Green/Yellow), Jayadeva Hospital (Yellow/Pink)
  - Timings are from news and guide sites, because the BMRCL timetable page wouldn't load. Colours are close to the real ones, not official values.
- **Mumbai (77 stations):**
  - Line 1, 2A, 3 (Aqua), 2B (Chembur – Mandale only), and 7 & 9 (Red)
  - 7 & 9 are one line (Kashigaon – Gundavali), because trains run through without a change at Dahisar East
  - Interchanges: Marol Naka (1/3), Dahisar East (2A/7&9)
  - Walks: D N Nagar ↔ Andheri West, WEH ↔ Gundavali, Andheri ↔ MIDC-Andheri, Aarey ↔ Aarey JVLR. Walking times are estimates.
  - Line 4/4A was still waiting for its safety clearance, so it isn't in yet
- **Delhi (275 stations, 11 lines):**
  - Red, Yellow, Blue (with the Vaishali branch), Green (with the Kirti Nagar branch), Violet, Pink (a ring plus the Shiv Vihar branch), Magenta (two separate open sections), Grey, Airport Express, Aqua (Noida, run by NMRC) and Rapid Metro Gurugram
  - Walks: Noida Sec 52 ↔ 51, Sikanderpur ↔ Rapid Sikanderpur, Dhaula Kuan ↔ Durgabai Deshmukh South Campus
  - Feb/May 2026 renames are in, with the old names kept as other spellings (Seva Teerth, Madhuban Chowk, Dwarka-Kakrola and others)
  - Not open yet: the Golden Line, Magenta's Krishna Park Ext – Deepali Chowk and Majlis Park – RK Ashram Marg, and Soorghat
  - Timings come from metrodelhi.org, which cites DMRC data from Dec 2026, not from DMRC itself

## Backlog (pick any)

1. **Check walking times** on the ground, and add any more footbridge pairs.
2. **From → To for cab, auto and bus.** These would use free-text places learned from your entries rather than stations.
3. **Fare estimates** from each city's official fare slabs, for routes you haven't ridden yet.
4. **More cities:** Chennai, Hyderabad, Pune, Kolkata, Kochi, Ahmedabad and the others already in `MetroDesign`. Add a JSON file, a `Metro.cityFor` case and an entry in `Metro.CITIES`.
5. **Lines still to open:**
   - Bengaluru: Pink phase 2 (to MG Road and Nagawara), Blue (airport)
   - Mumbai: Line 4/4A, the rest of Line 9 (to Subhash Chandra Bose Stadium), 2B to Andheri West, Line 5
   - Delhi: whatever Phase 4 stretches open after the file's `asOf` date

   Re-check sources and bump `asOf`.
6. **Route on the entry list:** show "Majestic → MG Road" under a ride in the ledger. Today it only shows inside the entry.
7. **A zoomable schematic map** of the whole city, not just per-line strips.
8. **Monthly metro view** on Insights: rides, spend, most used stations.
9. **Move it to main:** flip `METRO_ROUTES` to on for everyone, and renumber the migration to match main's database version when merging.
