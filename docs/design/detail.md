# Stock Detail & Candlestick (K-Line) Specification — `market_viewer`

Authoritative layout, geometry, Yahoo Finance v8 data mapping, interaction, and state specification for the **Stock Detail** screen in `info.zhuoyin.marketviewer` (Android, Kotlin + Jetpack Compose). All visual tokens are defined in [tokens.md](tokens.md) and [tokens.json](tokens.json).

Mockups:
- 1D Intraday (Dark / Light): [detail-dark-1d.html](mockups/detail-dark-1d.html) · [detail-light-1d.html](mockups/detail-light-1d.html)
- 1D 23/5 Overnight (Dark / Light): [detail-overnight-dark.html](mockups/detail-overnight-dark.html) · [detail-overnight-light.html](mockups/detail-overnight-light.html)
- 1D Daily Pause & Holiday: [detail-paused-dark.html](mockups/detail-paused-dark.html) · [detail-holiday-light.html](mockups/detail-holiday-light.html)
- 1Y Long Range (Dark / Light): [detail-dark-1y.html](mockups/detail-dark-1y.html) · [detail-light-1y.html](mockups/detail-light-1y.html)
- Single-Pane Landscape Phone (`852 × 393 dp`, 2-Col): [detail-landscape-single-pane-dark.html](mockups/detail-landscape-single-pane-dark.html)
- Cold-Cache Loading Skeleton (`393 × 852 dp`): [detail-chart-skeleton-dark.html](mockups/detail-chart-skeleton-dark.html)
- Unavailable / Closed State: [detail-unavailable.html](mockups/detail-unavailable.html)

For complete US 23/5 trading schedule, holiday/early-close calendar, exact session strings, chip tokens, and refresh scheduling rules, see [sessions.md](sessions.md).

---

## 1. Visual Direction & Screen Anatomy (`393 × 852 dp` Reference)

The Stock Detail screen continues the exact **iOS Stocks** aesthetic established on the Stock List: pure `#000000` OLED dark canvas (`#FFFFFF` light canvas), high-contrast tabular numerals (`fontFeatureSettings = "tnum"`), hairline `0.5dp` rules, neutral elevated range chips that never compete visually with green/red candlesticks, and a flat 2-column Key Statistics grid below the chart.

```text
+-------------------------------------------------------+  Status Bar (WindowInsets.statusBars)
| < Stocks                                [✓ Watchlist] |  Top Nav Bar (52dp)
+-------------------------------------------------------+
| NVDA   NASDAQ · USD                                   |  Ticker (28sp Bold) + Exchange (12sp SemiBold)
| NVIDIA Corporation                                    |  Company Name (14sp Regular)
| Schedule: US 23/5 · Nasdaq                            |  Per-ticker resolved schedule (11.5sp Medium)
| ----------------------------------------------------- |  0.5dp hairline (inset 16dp)
| 138.81                                                |  Hero Price (36sp Bold tnum — official close)
| -11.76 (-7.81%)  At close · Fri Dec 4                 |  Delta (15sp SemiBold tnum) + Close date context
| [☾ Overnight] 138.07  -0.74 (-0.53%)                  |  Extended-hours / Market closed line
| • Mon Dec 7 trading day · Sun 10:48 PM EST            |  Trade-date + wall-clock / Reopen meta line (12sp)
|                                                       |
|  [1D]    1W     1M     3M     1Y     5Y               |  Range Chips (30dp visual / 48dp touch)
|                                                       |
| O —  H —  L —  C —                       No candles · 1D|  Selected/Latest Candle OHLC Readout (20dp)
| +-------------------------------------------+ 140.50  |  <- Candlestick Pane (182dp on 393x852) + Y-Axis (48dp)
| | OVERNIGHT  |  PRE   |  REGULAR  |  POST   | 138.81  |     Left-to-right resolved schedule (9 PM D-1 -> 8 PM D),
| |  • (9:02)  |        | 9:30  4PM |         | 136.83  |     Nasdaq last-sale line/dots, dotted Prev Close baseline,
| |            |        |           |         | 135.00  |     zero floating center overlay box
| +-------------------------------------------+         |  <- 0.5dp divider
| | VOL                                       |         |  <- Volume Sub-Pane (68dp on 393x852, optional)
| +-------------------------------------------+         |
| 9 PM        4 AM     9:30       4 PM     8 PM    ET   |  <- Schedule-aligned X-Axis (20dp)
| ● Nasdaq last sale · through 9:02 PM   ■ Night ■Pre ■Post| <- Under-chart Caption & Legend (18dp)
| ----------------------------------------------------- |  0.5dp hairline
| KEY STATISTICS                Regular session · Fri Dec 4|  Stats Panel Session Header (16dp)
| Open         148.40  |  Prev Close            150.57  |  Key Statistics 2-Col Grid
| Day High     149.15  |  Day Low               137.90  |  (33-36dp per row, 0.5dp dividers)
| 52W High     153.13  |  52W Low                75.61  |
| Volume        68.4M  |  Exchange              NASDAQ  |
|                                                       |
| Data via Yahoo Finance · Delayed up to 15 min         |  Footer attribution (11.5sp)
+-------------------------------------------------------+  Navigation Bar (WindowInsets.navigationBars)
```

---

## 2. Exact Measurements (`dp` / `sp`)

### 2.1 Top Navigation Bar (`height = 52dp`)
- **Horizontal padding**: `start = 8dp` (so the `48dp` back target aligns cleanly to the `16dp` visual margin), `end = 16dp`.
- **Back Navigation (Left)**:
  - Touch target: minimum `48dp × 48dp` (`Modifier.heightIn(min = 48.dp)`).
  - Vector chevron icon: `22dp × 22dp`, stroke `2.4dp`, `StrokeCap.Round`, `StrokeJoin.Round`, tint `color.accent.interactive` (`#0A84FF` dark / `#007AFF` light).
  - Context label (`marginStart = 0dp` optical): `"Stocks"` when opened from Watchlist, `"Search"` when opened from Search — `16sp` Regular (`400`), `color.accent.interactive`.
  - System back button / predictive back gesture behaves identically to tapping Back.
- **Compact Scrolled Title (Center, optional on scroll > `84dp`)**:
  - Cross-fades in ticker (`15sp` Bold, `color.text.primary`) and price (`13sp` SemiBold `tnum`, `color.text.secondary`) when scrolled down to statistics.
- **Watchlist Action Pill (Right)**:
  - Visual capsule: `height = 32dp`, `radius = 16dp` (`radius.watchlistPill`), `paddingHorizontal = 12dp`, wrapped inside a `48dp` vertical touch target.
  - **State A — Not in Watchlist** (e.g., opened from Search):
    - Fill: `color.accent.interactive` (`#0A84FF` dark / `#007AFF` light).
    - Content: `14dp` `+` vector icon (`2.2dp` stroke) + `5dp` gap + `"Watchlist"` (`13sp` SemiBold `600`, `#FFFFFF`).
    - TalkBack `contentDescription`: `"Add <SYMBOL> to watchlist"`.
    - On tap: immediately inserts ticker into local watchlist, flips pill to State B (`✓ Watchlist`), triggers widget broadcast refresh, and displays snackbar `"Added <SYMBOL> to watchlist"` (`3000ms`).
  - **State B — Already in Watchlist**:
    - Fill: `color.bg.surfaceElevated` (`#2C2C2E` dark / `#E5E5EA` light), `0.5dp` border (`#14FFFFFF` dark / `#0F000000` light).
    - Content: `14dp` checkmark vector icon (`2.4dp` stroke, semantic green `#30D158` dark / `#248A3D` light) + `5dp` gap + `"Watchlist"` (`13sp` SemiBold `600`, `color.text.primary`).
    - TalkBack `contentDescription`: `"Remove <SYMBOL> from watchlist"`.
    - On tap: removes ticker from local watchlist immediately, flips pill to State A (`+ Watchlist`), triggers widget broadcast refresh, and displays Undo snackbar `"Removed <SYMBOL> from watchlist"` with `[Undo]` action (**`7000ms`** in v0.1.6 Fold-8 polish, up from `4000ms`, positioned `16dp + navigationBars` from bottom).

### 2.2 Header & Price Block (`paddingHorizontal = 16dp`)
- **Ticker Row (`paddingTop = 4dp`)**:
  - Ticker symbol: `type.detailTicker` (`28sp` Bold `700`, LH `32sp`, LS `-0.4sp`, `color.text.primary`), single line.
  - Exchange & Currency tag (`marginStart = 8dp`, baseline-aligned): e.g. `"NASDAQ · USD"` — `12sp` SemiBold (`600`), LH `16sp`, LS `+0.2sp`, `color.text.secondary`.
- **Company Name (`marginTop = 2dp`)**:
  - `type.detailCompany` (`14sp` Regular `400`, LH `18sp`, `color.text.secondary`), `maxLines = 2`, `TextOverflow.Ellipsis`.
- **Per-Ticker Resolved Schedule Line (`marginTop = 3dp`)**:
  - Derived from the ticker's resolved exchange calendar before charting (see [sessions.md](sessions.md) §1): e.g. **`Schedule: US 23/5 · Nasdaq`** (`NVDA`, `QQQ`, `IBKR`, `AMD`, `AAPL`, `GOOG`, `AMZN`, `META`, `TSLA`), **`Schedule: US 23/5 · NYSE Arca`** (`VOO`, NYSE-listed NMS names), or non-US venue (`Schedule: TSX · 9:30 AM–4:00 PM ET`, `Schedule: Crypto · 24/7`).
  - Style: `11.5sp` Medium (`500`), LH `15sp`, `color.text.tertiary`, single line (`TextOverflow.Ellipsis`). Omit on unavailable/unlisted tickers (`SPCX`).
- **Divider**: `marginTop = 10dp`, `marginBottom = 12dp`, `0.5dp` height, `color.divider.hairline` (`#262628` dark / `#E5E5EA` light), inset `16dp` start and end.
- **Hero Price**:
  - `type.detailPrice` (`36sp` Bold `700`, LH `40sp`, LS `-0.6sp`, `tnum`, `color.text.primary`).
  - Formatting: 2 decimal places (`142.88`, `428.50`); 4 decimal places when `0 < price < 1.00`; `"—"` (`color.text.secondary`) when unavailable.
- **Colored Change Line (`marginTop = 4dp`, horizontal `Row`, `gap = 8dp`, baseline-aligned)**:
  - Delta text: `type.detailChange` (`15sp` SemiBold `600`, LH `20sp`, LS `-0.1sp`, `tnum`), colored by resolved semantic `text` color (see §5):
    - Format: **`+3.84 (+2.76%)`** or **`-10.12 (-1.49%)`** or **`0.00 (0.00%)`**.
    - For `1D`: computed from `regularMarketPrice - chartPreviousClose`.
    - For `1W` / `1M` / `3M` / `1Y` / `5Y`: computed across the selected range (`lastCandle.close - firstCandle.open`, or `lastCandle.close - chartPreviousClose` if available for the range).
  - Range context label: `13sp` Regular (`400`), `color.text.secondary`:
    - `1D` → `"Today"` during `REGULAR`, or **`"At close · <EEE MMM d>"`** outside regular hours (e.g. `"At close · Fri Dec 4"`)
    - `1W` → `"Past Week"`
    - `1M` → `"Past Month"`
    - `3M` → `"Past 3 Months"`
    - `1Y` → `"Past Year"`
    - `5Y` → `"Past 5 Years"`
- **Extended-Hours / 23/5 Session Status Sub-Line (`marginTop = 6dp`)**:
  - Always visible below the official regular change line whenever the market is outside normal regular hours (or on an early-close day), keeping official regular OHLC/close strictly separate from extended prints (full state matrix in [sessions.md](sessions.md) §4):
    - **Active Extended / Overnight Session (`Overnight`, `Pre-Market`, `After Hours`)**:
      - Inline session chip (`height = 20dp`, `paddingHorizontal = 7dp`, `radius = 6dp`, `0.5dp` `chipBorder`, fill `chipBg`, `10dp` leading vector glyph + `11sp` SemiBold `chipText`):
        - `Overnight` (Sun–Thu `9:00 PM (D-1) – 3:55 AM (D)` Nasdaq / `4:00 AM (D)` Arca, crescent moon): `color.session.overnight.*` (`#9E9BFF` D / `#4338CA` L)
        - `Pre-Market` (`4:00 – 9:30 AM ET`, rising sun): `color.session.preMarket.*` (`#64D2FF` D / `#006B9A` L)
        - `After Hours` (`4:00 – 8:00 PM ET`, twilight): `color.session.afterHours.*` (`#BF94FF` D / `#6001D2` L)
      - Extended price (`marginStart = 6dp`): `type.detailExtended` (`13sp` SemiBold `tnum`, `color.text.primary`), e.g. `138.07`.
      - Extended delta vs. official regular close (`marginStart = 5dp`): `13sp` SemiBold `tnum`, semantic gain/loss color (respects `invertGainLoss`), e.g. `-0.74 (-0.53%)`. Keeping the wall-clock timestamp on the Trade-Date Meta Line directly below keeps Line 3 compact and prevents awkward wraps on `< 345dp` Fold cover screens.
      - Wrap cleanly via `FlowRow` on narrow `< 345dp` Fold cover screens or `fontScale >= 1.2×`.
    - **Daily Pause (`8:00 – 9:00 PM ET` Mon–Thu, inter-day boundary)**:
      - `[Market closed]` neutral chip (`color.session.closed.*`) + **`Mon 8:30 PM EST`** (`12.5sp` Medium `tnum`, `color.text.secondary`, weekday-qualified `EEE h:mm a z` in `Locale.US`).
    - **Holiday Daytime**:
      - `[Market closed]` neutral chip + **`<Holiday Name> · <EEE h:mm a z>`** (e.g., `MLK Day · Mon 2:00 PM EST`, `Good Friday · Fri 2:00 PM EDT`).
    - **Weekend Closed (Fri `8:00 PM` – Sun `9:00 PM ET`)**:
      - `[Market closed]` neutral chip + **`Weekend · <EEE h:mm a z>`** (e.g., `Weekend · Sat 2:00 PM EST`, `Weekend · Sun 2:00 PM EST`).
    - **Early-Close Day (`1:00 PM ET` regular close)**:
      - `[Early close 1:00 PM]` amber chip (`color.session.earlyClose.*`) + `Closes 1:00 PM · Post ends 5:00 PM` shown during Pre-Market & Regular hours.
- **Trade-Date / Wall-Clock / Reopen Meta Line (`marginTop = 5dp`, beneath the Extended/Status line)**:
  - **Active Extended Sessions (`OVERNIGHT`, `PRE_MARKET`, `AFTER_HOURS`)**: Always pair the trading day with the weekday-qualified live header quote timestamp (all strictly `Locale.US` / `America/New_York`) so trade date and wall-clock time are never confused: `5dp` session-colored dot + `6dp` gap + **`<EEE MMM d> trading day · <EEE h:mm a z>`** (e.g., **`Mon Dec 7 trading day · Sun 10:48 PM EST`**, **`Mon Dec 7 trading day · Mon 7:12 AM EST`**, **`Fri Dec 4 trading day · Fri 7:59 PM EST`** — early-close After Hours appends `· Ends 5:00 PM`). Timestamp **always reflects the live header quote time**, even when the Nasdaq overnight chart line lags.
  - **Closed / Paused (`PAUSED`, `HOLIDAY`, `WEEKEND_CLOSED`)**: Show the **unambiguous general-case reopen string** with a `color.text.tertiary` dot (never `"<Day> opens 9:00 PM"`; full matrix in [sessions.md](sessions.md) §4.2–§4.3):
    - Same evening reopen (`D_open == today`): **`Paused · Tue Dec 8 trading day starts 9:00 PM tonight`** (Pause) or **`Holiday · Tue Jan 19 trading day starts 9:00 PM tonight`** (MLK Day Mon Jan 18, 2027 daytime).
    - Later evening reopen (`D_open > today`): **`Mon Dec 7 trading day starts Sun 9:00 PM`** (Weekend Fri–Sat), **`Holiday · Mon Apr 5 trading day starts Sun 9:00 PM`** (Fri holiday), or **`Holiday weekend · Tue Jan 19 trading day starts Mon Jan 18, 9:00 PM`** (long holiday weekend).
  - Omitted during normal `REGULAR` hours (calendar date = trade date).

### 2.3 Range Selector Chips (`1D`, `1W`, `1M`, `3M`, `1Y`, `5Y`)
- **Container**: `paddingHorizontal = 16dp`, `marginTop = 10dp`, `marginBottom = 6dp`, `Row` with `Arrangement.SpaceBetween` (`gap = 4dp` minimum). On ultra-narrow `< 320dp` screens or `fontScale > 1.3`, allow smooth horizontal scroll.
- **Chip dimensions**:
  - Visual box: `height = 30dp`, `minWidth = 44dp`, `paddingHorizontal = 10dp`, `radius = 8dp` (`radius.chip`).
  - Touch target: expanded vertically to `48dp` (`44×48dp` minimum; evenly distributed slots on `393dp` yield `~56×48dp` each).
- **States**:
  - **Selected**: Fill `color.chip.selectedBg` (`#2C2C2E` dark / `#E5E5EA` light), `0.5dp` border `color.chip.selectedBorder` (`#14FFFFFF` dark / `#0F000000` light), text `color.chip.selectedText` (`#FFFFFF` dark / `#000000` light), `13sp` **Bold (700)** `tnum`.
  - **Unselected**: Transparent fill, no border, text `color.chip.unselectedText` (`#8E8E93` dark / `#6C6C70` light), `13sp` **SemiBold (600)** `tnum`.
  - **Disabled (unavailable ticker)**: Transparent fill, text `color.chip.disabledText` (`#636366` dark / `#AEAEB2` light), `alpha = 0.55`.
- **Transition**: Switching range crossfades the chart plot (`150ms`, instant if reduced motion is active). Keep previously rendered candles dimmed (`alpha = 0.45`) with a subtle `2dp` indeterminate top progress bar (`color.accent.interactive`) while fetching the newly selected range—never flash a blank box.

### 2.4 Candlestick (K-Line) Chart Module (Responsive Height: `192–328 dp` + `20dp` OHLC strip)
- **Selected-Candle OHLC Readout Strip (`height = 20dp`, `paddingHorizontal = 16dp`, `marginBottom = 4dp`)**:
  - **Scope & Distinction**: This strip displays the **selected (or latest) individual candle's O/H/L/C** — it is explicitly **distinct from the full-day regular-session Key Statistics panel below the chart**. Never copy full-day regular-session `Open / Day High / Day Low / Close` into this strip.
  - **Left**: `O 141.32  H 141.58  L 141.18  C 141.40` — `type.chartOhlc` (`11.5sp` Medium `tnum`), letters `O/H/L/C` in `color.text.tertiary`, numbers in `color.text.secondary` at rest (or `color.text.primary` while actively scrubbing). When **0 OHLC candles exist** (e.g., active Overnight showing only Nasdaq last-sale points or empty plot), render **`O —  H —  L —  C —`**. When scrubbing a Nasdaq overnight last-sale point, replace O/H/L/C with **`Last 138.28`** (do not fabricate OHLC from a single sale).
  - **Right** (`11sp` Medium `tnum`, `color.text.secondary` while scrubbing / `color.text.tertiary` at rest): Explicitly labels WHICH candle or point is shown:
    - Scrubbing a candle: **`Candle · <h:mm a>`** (e.g., `Candle · 2:15 PM` on `1D`, `Candle · Nov 19` on `1M`, `Candle · Wk of Oct 12` on `1Y`).
    - Scrubbing an overnight last-sale point: **`Sale · <h:mm a> ET`** (e.g., `Sale · 9:02 PM ET`).
    - At rest (latest candle shown): **`Candle · <lastCandleTime>`** (e.g., `Candle · 7:45 PM` during Pause, `Candle · Fri 7:45 PM` on Holiday/Weekend, `Candle · 1W` on `1Y`).
    - At rest with 0 candles (active Overnight): **`No candles · 1D`**.
- **Chart Canvas Container (`paddingHorizontal = 16dp`, total height `chartTotalHeightDp = 32dp + clamp(160dp, round(0.30 × paneHeightDp), 296dp)` — `270dp` on `393 × 852 dp` phone)**:
  - **Plot Area Width**: `paneWidth - 2 × outerHPadding - 48dp (Y-axis right gutter)` (`313dp` on a `393dp` phone).
  - **Candlestick Pane**: `candlePaneHeightDp = chartTotalHeightDp - volumePaneHeightDp - 20dp` (`182dp` on `393 × 852 dp`; `topPadding = 8dp`, `bottomPadding = 8dp` inside plot so wicks never clip). Expands to `chartTotalHeightDp - 20dp` (`250dp` on `393 × 852 dp`) when volume data is absent.
  - **Volume Sub-Pane (Optional)** uses 60–76 dp (68 dp on a 393 × 852 dp phone). The right axis shows zero, midpoint and a rounded upper bound. The readout shows the latest candle’s share count. Holding and dragging highlights a single bar and shows its exact count. A price-only overnight print shows a dash. Omit the pane when no candle has positive volume.
  - **Y-Axis Price Gutter (Right)**: `width = 48dp`, right-aligned `type.chartAxis` (`11sp` Medium `tnum`, `color.chart.axisText`), 4 evenly spaced price ticks aligned to the 4 horizontal gridlines.
  - **X-Axis Time Row (Bottom)**: fixed `height = 20dp`, `paddingTop = 4dp`, 4–5 evenly spaced ticks aligned to vertical gridlines (`type.chartAxis`, `11sp` Medium `tnum`, `color.chart.axisText`).
  - **Exact identity**: `candlePaneHeightDp + volumePaneHeightDp + xAxisHeightDp (20dp) == chartTotalHeightDp` for every window size.

#### 2.4.1 Responsive Chart Height Rule & Vertical Budget Arithmetic (Round 4b)

Chart height is computed strictly from the Detail pane's usable height **`paneHeightDp`** (`BoxWithConstraints.maxHeight` inside `WindowInsets.systemBars` = `windowHeightDp - statusBarDp - navBarDp`) — **never hardcoded to device models** (`Build.MODEL`) or static fixed heights:

```kotlin
val baseHeight = (paneHeightDp * 0.30f).roundToInt().dp.coerceIn(160.dp, 296.dp)
val chartTotalHeightDp = baseHeight + 32.dp
val xAxisHeightDp = 20.dp
val volumePaneHeightDp = if (hasVolume) {
    32.dp + (baseHeight.value * 0.15f).roundToInt().dp.coerceIn(28.dp, 44.dp)
} else 0.dp
val candlePaneHeightDp = chartTotalHeightDp - volumePaneHeightDp - xAxisHeightDp
```

##### Round 4b baseline before the volume axis

The historical budgets below predate the extra 32 dp. Add 32 dp to the plot and volume heights and subtract 32 dp from the remaining space. The last statistics rows may require scrolling.

All vertical budgets below use the **worst-case tallest US 23/5 Overnight/Extended header** (Identity + `Schedule` line + divider + Hero price + delta + extended session chip + trade-date/wall-clock meta + range chips + OHLC strip) plus the `22dp` `1D` under-chart caption row (`4dp` top margin + `18dp` row). Regular-hours sessions omit the schedule/meta lines and gain an additional `34–36dp` of headroom. Below the caption, **`KEY STATISTICS`** requires **`32.5 dp`** (`12.5dp` divider + `20dp` header row) + **`34.5 dp` per row** (`34dp` row + `0.5dp` hairline; `138dp` for all 4 rows) + `24dp` footer.

| Posture / Window (`W × H dp`) | System Bars | Usable `paneHeightDp` | `chartTotalHeightDp` (`Candle + Vol + X`) | Header Budget (Worst 23/5 / Typ.) | Caption (`1D`) | Remaining Below Caption (Worst 23/5) | Visible Stats Above Fold (0 Scroll) |
|---|---|---|---|---|---|---|---|
| **Two-Pane Inner Landscape — Ref (`1100 × 840`)** *(inline price+delta)* | `52 dp` | **`788 dp`** | **`236 dp`** (`181 + 35 + 20`) | `246 dp` / `212 dp` | `22 dp` | **`284 dp`** (`788 - 504`) | **`KEY STATISTICS` + ALL 4 rows + footer** (`194.5 dp` used, `+89.5 dp` spare) |
| **Two-Pane Inner Landscape — Physical Z Fold 8 `2448×1848px @ 420 dpi` (`933 × 704`)** | `56 dp` | **`648 dp`** | **`194 dp`** (`145 + 29 + 20`) | `246 dp` / `212 dp` | `22 dp` | **`186 dp`** (`648 - 462`) | **`KEY STATISTICS` + ALL 4 rows** (`170.5 dp` used, `+15.5 dp` spare) |
| **Two-Pane Inner Landscape — Physical Z Fold 8 `2448×1848px @ 440 dpi` (`890 × 672`)** | `56 dp` | **`616 dp`** | **`185 dp`** (`137 + 28 + 20`) | `246 dp` / `212 dp` | `22 dp` | **`163 dp`** (`616 - 453`) | **`KEY STATISTICS` + 3 full rows** (`136 dp` used, Row 4 peeks `+27 dp`) |
| **Two-Pane Inner Landscape — Physical Z Fold 8 `2448×1848px @ 460 dpi` (`852 × 643`)** | `56 dp` | **`587 dp`** | **`176 dp`** (`128 + 28 + 20`) | `246 dp` / `212 dp` | `22 dp` | **`143 dp`** (`587 - 444`) | **`KEY STATISTICS` + 3 full rows** (`136 dp` used; even w/ `48dp` 3-button nav + stacked price: `paneH = 563`, `chart = 169`, `102 dp` left → **Header + 2 full rows**) |
| **Two-Pane Inner Portrait (`840 × 1100`)** | `52 dp` | **`1048 dp`** | **`296 dp`** (`232 + 44 + 20`) | `284 dp` / `260 dp` | `22 dp` | **`446 dp`** (`1048 - 602`) | **`KEY STATISTICS` + ALL 4 rows + footer** |
| **Single-Pane Portrait Phone (`393 × 852`)** *(incl. `52dp` Top Bar)* | `60 dp` | **`792 dp`** | **`238 dp`** (`182 + 36 + 20`) | `326 dp` / `304 dp` | `22 dp` | **`206 dp`** (`792 - 586`) | **`KEY STATISTICS` + ALL 4 rows + footer** (`194.5 dp` used) |
| **Single-Pane Fold Cover (`345 × 844`)** *(incl. `52dp` Top Bar)* | `60 dp` | **`784 dp`** | **`235 dp`** (`180 + 35 + 20`) | `326 dp` / `304 dp` | `22 dp` | **`201 dp`** (`784 - 583`) | **`KEY STATISTICS` + ALL 4 rows + footer** (`>= 3` rows if ext-line wraps) |
| **Single-Pane Landscape Phone (`852 × 393`)** *(2-Col Arrangement)* | `44 dp` | **`349 dp`** | **`160 dp`** (`112 + 28 + 20`) | `44.5 dp` top bar + `118 dp` left header | `19 dp` | **Dedicated Right Column (`304.5 dp` tall)** | **ALL 8 Key Statistics rows beside chart (0 scroll)** |

> **Physical Z Fold 8 `2448 × 1848 px` DPI note**: At One UI low display zoom (`~360 dpi`, `2.25×`), `2448 × 1848 px` maps to `1088 × 821 dp` (matching the `1100 × 840 dp` reference, `chart = 231–236 dp`). At higher One UI default/medium zoom (`420–460 dpi`, `2.625–2.875×`), the exact window shrinks to `933 × 704 dp` down to `852 × 643 dp` (`paneHeightDp = 648–587 dp`). Because `0.30 × paneHeightDp` scales continuously down to `194–176 dp`, **`KEY STATISTICS` + at least Rows 1–3 (and all 4 rows at `<= 420 dpi` and `1100 × 840 dp`) stay visible above the fold across every One UI screen zoom level**.

##### Vertical Budget Breakdown (Two-Pane Landscape vs. Single-Pane Portrait)
- **Two-Pane Landscape Header (`246 dp` worst-case 23/5 / `212 dp` typical)**:
  - Identity (`paddingTop 10dp` + Ticker `32dp` + Company `20dp` + Schedule `17dp` = `79dp`; `62dp` without Schedule)
  - Hairline (`8dp + 0.5dp + 8dp` = `16.5dp`)
  - Price & Session (`40dp` inline hero price + delta on `detailWidth >= 560dp`, `+ 26dp` extended chip/price/delta, `+ 19dp` trade-date/wall-clock meta = `85dp`; `66dp` typical)
  - Range chips (`8dp + 30dp visual + 4dp` = `42dp`; vertical `48dp` touch bounds overlap adjacent margin)
  - OHLC strip (`20dp + 4dp` = `24dp`)
  - Total = `79 + 16.5 + 85 + 42 + 24 = 246.5 dp` (`~246 dp`).
- **Single-Pane Portrait Phone Header (`326 dp` worst-case 23/5 / `304 dp` typical)**:
  - Top Nav Bar (`52dp`) + Identity (`4 + 32 + 20 + 17 = 73dp`) + Divider (`10 + 0.5 + 12 = 22.5dp`) + Stacked Price/Session (`40 + 24 + 26 + 19 = 109dp`) + Range chips (`10 + 30 + 6 = 46dp`) + OHLC strip (`20 + 4 = 24dp`) = `326.5 dp` (`~326 dp`).
- **Chart + Caption**:
  - Chart (`chartTotalHeightDp = 160–296 dp`: candle pane + optional volume pane + `20dp` X-axis) + `1D` Caption (`4dp` top margin + `18dp` height = `22dp`).

##### Very Short Wide Windows (`paneHeightDp < 440 dp && paneWidthDp >= 600 dp`) — **2-Column Landscape Single-Pane Arrangement**
Mockup: [detail-landscape-single-pane-dark.html](mockups/detail-landscape-single-pane-dark.html)

When in Single-Pane mode on a landscape phone (`852 × 393 dp`, `paneHeightDp = 349 dp`), rotated Fold cover (`844 × 345 dp`, `paneHeightDp = 301 dp`), or wide-but-short freeform window (`windowHeightDp < 480 dp && windowWidthDp >= 600 dp`, i.e., `paneHeightDp < 440 dp && paneWidthDp >= 600 dp`), **Key Statistics moves beside the chart in a 2-column landscape arrangement**:
- **Decision & Justification (vs. single-column scrolling stack)**:
  1. *Protects candlestick aspect ratio*: Stretching a `160dp`-tall chart across `820dp` produces a distorted `5.1:1` flat ribbon. Constraining the chart to the left `64%` (`~516dp` on `852dp`) yields a natural `~3.2:1` plot ratio with crisp candles and readable slope.
  2. *Zero-scroll stats visibility*: On a `349dp`-tall landscape phone, a single vertical column leaves `< 15dp` below a `160dp` chart — cutting off every stat row. Placing `KEY STATISTICS` in a dedicated right `36%` (`~286dp`) column surfaces the header plus **all 8 statistics rows immediately with zero scroll** (`6–8` rows on `345dp`-tall rotated covers).
  3. *Preserves the single chart-height formula*: Uses the exact same `clamp(160.dp, 0.30f * paneHeightDp, 296.dp)` floor (`160dp`) with zero device-model conditionals.
- **Exact `852 × 393 dp` (`paneHeightDp = 349 dp`) Arithmetic**:
  - **Compact Unified Top Bar (`44dp` + `0.5dp` hairline = `44.5dp`, leaving `304.5dp` body height)**: Left = `< Stocks` (`48dp` target) + `NVDA` (`18sp Bold`) + `NASDAQ · USD` (`11.5sp`) + `NVIDIA Corporation` (`12.5sp`, ellipsized); Right = subtle `Schedule` tag (on `>= 720dp`) + `[✓ Watchlist]` pill (`30dp` visual inside `44dp` bar).
  - **Left Column (`weight(0.64f)`, `~516dp`, independently scrollable only on `< 345dp` height or `fontScale > 1.15×`)**:
    - Compact inline Price + Session (`paddingTop 6dp` + `30dp` hero `26sp` price/delta/close context + `4dp` gap + `20dp` extended chip/price/trade-date inline = `60dp`)
    - Range chips (`6dp + 28dp visual + 4dp` = `38dp`)
    - OHLC strip (`18dp + 2dp` = `20dp`)
    - Chart canvas (**`160dp`** = `112dp` candle + `28dp` volume + `20dp` X-axis)
    - Under-chart caption (`3dp + 16dp` = `19dp`)
    - **Left total = `297 dp <= 304.5 dp`** (`+7.5dp` clean breathing room, zero clipping).
  - **Vertical Hairline**: `0.5dp` `color.divider.hairline` (`8dp` gutter each side).
  - **Right Column (`weight(0.36f)`, `~286dp`, independently `verticalScroll`-able)**:
    - `paddingTop = 8dp` + `KEY STATISTICS` & `Regular · Fri Dec 4` header (`18dp`) + **8 single-column stat rows** (`8 × 31dp = 248dp`) + compact footer (`paddingTop = 6dp`, **`paddingBottom = 16dp`** minimum clearance, `11sp` / `LH 14.5sp`, `maxLines = 2`).
    - **v0.1.6 Fold-8 Landscape Footer Rule**: The Yahoo Finance source attribution footer **MUST never clip** in either Single-Pane Landscape (2-column right pane) or Two-Pane Landscape. If the 8 rows + footer fit within viewport height, the footer renders 100% visible with `>= 16dp` bottom clearance; on shorter windows (e.g., `345dp` Fold cover landscape, `fontScale > 1.0×`, or Two-Pane landscape `587–648dp`), the containing `Column(Modifier.verticalScroll(...))` MUST scroll smoothly all the way past the footer with full `paddingBottom` (`16dp` compact 2-column / `24dp` single-column & Two-Pane, inside `safeDrawingPadding()`) so the last line never sits cut off against the bottom screen edge or gesture bar. Left chart column (`weight(0.64f)`) likewise keeps `paddingBottom = 12dp` below the under-chart caption.
- **Short & Narrow Multi-Window Fallback (`paneHeightDp < 440 dp && paneWidthDp < 600 dp`)**: Too narrow for 2 columns; keeps standard single-column vertical layout with `chartTotalHeightDp = 160dp` and smooth vertical scrolling to Key Statistics.

#### 2.4.2 Light Chart Loading Skeleton & Fast Fade-In (Round 4b)
Mockup: [detail-chart-skeleton-dark.html](mockups/detail-chart-skeleton-dark.html)

Never render an opaque solid grey placeholder rectangle inside the chart plot. While cold-cache chart data is loading, render a weightless structural skeleton directly on pure `color.bg.canvas` (`#000000` dark / `#FFFFFF` light) sized to the exact computed `chartTotalHeightDp` (zero layout shift on arrival):

- **Visual Anatomy (Zero Grey Box)**:
  - **Canvas**: Pure transparent over `color.bg.canvas` (no `#1C1C1E` / `#2C2C2E` slab container).
  - **Structural Grid**: 4 faint horizontal `0.5dp` gridlines (`color.chart.grid` at `alpha = 0.70`) + `0.5dp` candle/volume divider.
  - **Ghost Candlestick Wave**: `14` bars (`< 360dp`), `18` bars (`360–599dp`), or `24–28` bars (`>= 600dp`) spaced evenly across the plot width along a gentle organic curve (`22%–78%` vertical band): thin centered `1.2dp` wicks (`alpha = 0.55` of bar) + rounded bodies (`6–8dp` wide, `r = 1.5dp`, heights `14–40dp`) filled with neutral translucent **`color.chart.skeletonBar`** (`#14FFFFFF` dark / `#12000000` light) — strictly neutral (never green or red).
  - **Ghost Volume Stubs**: Matching faint bars (`6–20dp` tall, `alpha = 0.65` of `skeletonBar`) inside the volume sub-pane.
  - **Axis & OHLC Stubs**: 4 right-aligned Y-axis stubs (`34 × 8 dp`, `r = 4dp`) in the `48dp` gutter, 4–5 bottom X-axis stubs (`28 × 8 dp`, `r = 4dp`), and quiet `O —  H —  L —  C —` + a single `64 × 9 dp` right pill stub in the OHLC strip.
  - **Subtle Shimmer Sweep**: A soft `120dp`-wide sheen (`color.chart.skeletonHighlight`: `#24FFFFFF` dark / `#1F000000` light) sweeps left-to-right over **`1200 ms`** (`LinearEasing`), **strictly clipped to the ghost bars and axis stubs** (never washing across the empty background). Disabled completely (`static` silhouette) when `AnimatorDurationScale == 0`.
  - **Header & Stats Preservation**: Known Watchlist metadata (ticker, company, schedule, hero price, delta, extended quote) stays visible immediately at full opacity. Uncached stat values show compact `44 × 11 dp` (`r = 4dp`) neutral stubs beside visible stat labels.
- **Strict Visibility Contract (When It Shows vs. Must Never Show)**:
  - **SHOW ONLY when**: `chartState is Loading && candles.isEmpty()` (true cold-cache network request actively in flight). Apply an optional **`100 ms` grace delay** so memory/disk cache hits skip the skeleton entirely without a 1-frame flash.
  - **NEVER show after data-ready**: The moment `candles.isNotEmpty()` (or a terminal empty/unavailable/error state arrives), tear down the skeleton immediately and paint the real chart on the very first frame (bind `Canvas` / `drawWithCache` synchronously to state emission; never hold a stale placeholder boolean after data arrives).
  - **NEVER show on Range Switch (`1D` → `1Y`) when prior candles exist**: Dim existing candles to `alpha = 0.45` with the `2dp` top `color.accent.interactive` linear progress bar (`§2.3`) until the new range resolves, then crossfade (`150ms`).
  - **NEVER show during Pull-to-Refresh, background updates, or Unavailable (`SPCX`) / Error / Closed-Empty states**.
- **Fast Fade-In Transition (Skeleton → Real Chart)**:
  - Live chart fades in `0f → 1f` over **`160 ms`** (`motion.chartDataFadeInMs`, `FastOutSlowInEasing`) while the skeleton fades out `1f → 0f` over the first **`100 ms`** (zero blank dip between them).
  - Under reduced motion (`AnimatorDurationScale == 0`): **`0 ms`** instant swap on frame 1.
  - Never animate candles one-by-one left-to-right over multiple seconds; all candles, wicks, session zones, and volume bars appear together in `160 ms`.
- **Chart Chrome & Gridlines**:
  - **Horizontal gridlines**: 4 solid lines (`0.5dp`, `color.chart.grid`: `#1F1F22` dark / `#EBEBF0` light) spanning full plot width at `0%`, `33.3%`, `66.7%`, `100%` of the padded candlestick Y-range.
  - **Vertical gridlines**: 3–4 dashed lines (`0.5dp`, dash `2dp` / gap `3dp`, `color.chart.grid`) spanning both candlestick and volume panes.
  - **Previous-Close Reference Line (`1D` only)**: Rendered when `chartPreviousClose` is non-null and within `[minLow, maxHigh]`. Horizontal `1.0dp` dashed line (`dash = 2dp, gap = 3dp`, `StrokeCap.Round`, `color.chart.baseline`: `#59FFFFFF` dark / `#40000000` light) across plot width, with subtle right-axis label pill (`10.5sp` SemiBold `tnum`, fill `color.bg.surfaceElevated`, text `color.text.primary`) so the previous close price is immediately legible.
  - **Schedule-Driven `1D` Session Layout (`9:00 PM D-1 → 8:00 PM D`, `1D` only)**:
    - Resolve the ticker's trading schedule first (US 23/5 calendar for US NMS tickers; venue-native calendar for non-US/crypto/futures; Yahoo `currentTradingPeriod` fallback only).
    - For US 23/5 trading day `D`, lay out four proportional zones strictly left-to-right from `9:00 PM (D-1)` through `8:00 PM (D)`:
      1. **`OVERNIGHT` (LEFT-most, `30.4%`)**: `9:00 PM (D-1)` → `3:55 AM` (Nasdaq) / `4:00 AM` (Arca). Shade `color.session.overnight.chartBg`, top label `OVERNIGHT`, `0.75dp` dashed right boundary.
      2. **`PRE` (`23.9%`)**: `4:00 AM` → `9:30 AM`. Shade `color.session.preMarket.chartBg`, top label `PRE`, right **`9:30` Regular Open** dashed marker.
      3. **`REGULAR` (`28.3%`)**: `9:30 AM` → `4:00 PM` (`1:00 PM` early close). Pure unshaded canvas (`#000000` D / `#FFFFFF` L), full-opacity (`1.0`) candles framed by **`9:30` Open** and **`4 PM` (`1 PM`) Close** markers.
      4. **`POST` (RIGHT-most, `17.4%`)**: `4:00 PM` → `8:00 PM` (`1:00–5:00 PM` early close). Shade `color.session.afterHours.chartBg`, top label `POST`. Extended candles render at `opacity = 0.88`.
    - **Active Overnight (`9:00 PM D-1 → 3:55/4:00 AM D`, e.g., Sunday `10:48 PM EST` = `Mon Dec 7 trading day`)**:
      - Highlight the elapsed overnight sliver (`9:00 PM → now`) with a `1.25dp` solid indigo vertical `now` marker + top dot; keep future `PRE`/`REGULAR`/`POST` empty with softened (`0.65`) tint and open/close markers; draw the truthful prior regular-close dotted reference line (`138.81`).
      - Plot real **Nasdaq last-sale points** (`1.5dp` indigo polyline / `2.5dp` dots; never bridge gaps `> 5 min` or flat-fill to `now`) from `9:00 PM` through `lastPointTime`. **Never invent candles or plot Friday's candles inside Monday's `1D` chart.**
      - **Zero floating overlay box over the plot center**: Remove any floating `"Nasdaq last sale"` or empty-state card from the plot canvas. All source/freshness/empty information lives in the under-chart caption row below the X-axis. When an `OVERNIGHT` band has 0 prints, place at most a subtle, borderless corner hint (`9.5sp` Medium, `color.text.tertiary`, `alpha = 0.80`: `"No chart prints yet"` active / `"No overnight prints"` completed) in the **bottom-left corner** of the `OVERNIGHT` band (`x = 4.5dp, y = 179dp`), clear of the plot center and baseline.
      - **Stale overnight feed (`> 10 min` behind header quote)**: When `headerQuoteTime - lastChartPointTime > 10 min` (e.g., chart ends at `9:02 PM` while header quote is `Sun 10:48 PM EST`), the header quote remains live/current, the chart line stops cleanly at `9:02 PM` with an endpoint dot, and the under-chart left caption renders `5dp` amber dot + **`Nasdaq last sale · through 9:02 PM`** in `10.5sp` SemiBold `color.chart.staleText` (`#FFB340` D / `#8A5A00` L).
    - **Daily Pause (`8:00 – 9:00 PM ET` Mon–Thu — Inter-Day Boundary Decision)**: Never embed a `PAUSE` band inside a `1D` chart. During active `PAUSED`, keep the completed day `D` (`9 PM D-1 → 8 PM D`) visible and render an **`8dp` right-edge `45°` hatched termination strip** (`color.session.paused.hatchBg` + `1.0dp` `hatchStroke` @ `6.0dp` spacing) flush along the `8:00 PM` right border.
    - **X-Axis & Under-Chart Source Caption + Session Legend (`18dp` below X-axis, `1D` only)**: Boundary-aligned ticks **`9 PM`**, **`4 AM`**, **`9:30`**, **`4 PM`**, **`8 PM`** (`ET` under Y-axis; early close `1 PM`/`5 PM`; compact `9p`/`4a`/`9:30`/`4p`/`8p` on `< 345dp`). Directly beneath (`marginTop = 4dp`, `height = 18dp`, `paddingHorizontal = 16dp`), render a single row (`FlowRow` fallback on `< 345dp`): **Left** = feed source & freshness (`Nasdaq last sale · through 9:58 PM`, amber `● Nasdaq last sale · through 9:02 PM` when stale `> 10 min`, `No overnight chart data yet`, `[hatch] 8–9 PM pause`, or `MLK Day · US markets closed`); **Right** = left-to-right `8×8dp` session swatches (`Overnight`, `Pre`, `Post`; `Night` on `< 360dp`). See [sessions.md](sessions.md) §3 & §5.4.
- **Interactive Touch Scrub (Recommended Enhancement)**:
  - Long-press or horizontal drag across the chart canvas shows a `1.0dp` vertical crosshair (`color.chart.crosshair`) snapped to the nearest candle center, highlights that candle, and updates the OHLC strip with `[Timestamp]  O ... H ... L ... C ...`. Releasing restores the latest candle summary.

### 2.5 Candlestick Body & Wick Geometry

| Parameter | Formula / Exact Value | Rationale |
|---|---|---|
| **Slot width (`slotW`)** | `plotWidthDp / max(candleCount, 1)` | Even horizontal distribution across visible series |
| **Body width (`bodyW`)** | `clamp(slotW * 0.64f, min = 2.0dp, max = 10.0dp)` | Keeps candles crisp at 22 bars (`1M`: `9.0dp`) and 78 bars (`1D`: `2.6dp`) |
| **Minimum inter-candle gap** | `>= 1.0dp` (enforce `bodyW = min(bodyW, max(1.5dp, slotW - 1.0dp))`) | Prevents adjacent candles from bleeding into a solid block |
| **Body style** | Solid filled rectangle (`cornerRadius = 1.0dp` when `bodyW >= 4dp`, `0.5dp` when `< 4dp`) | Clean modern mobile K-line clarity on dark OLED & light surfaces |
| **Doji / flat candle (`open == close`)** | Minimum body height `1.5dp` centered on `y(close)` | Ensures flat candles remain visible instead of vanishing at `0dp` |
| **Wick (shadow) stroke** | `1.2dp` (`1.0dp` when `bodyW < 3.0dp`), `StrokeCap.Round`, centered at `candleCenterX` | Crisp vertical needle from `y(high)` to `y(low)` |
| **Volume bar geometry** | Same `candleCenterX` and `bodyW` as candlestick above; height scaled linearly to `[2dp, volumePaneHeight - 8dp]`; top corner radius `1.0dp` | Visual 1-to-1 vertical alignment between price bar and volume spike |
| **Client-side OHLC roll-up** | If a range returns `> 80` valid candles (e.g., `1D` `5m` + full pre/post session = ~160 bars), roll up consecutive buckets (`k = ceil(N / 64)`) using `open = first.open`, `high = max(high)`, `low = min(low)`, `close = last.close`, `volume = sum(volume)` | Guarantees `bodyW >= 2.5dp` and `gap >= 1.2dp` on every phone width without horizontal scroll |

### 2.6 Key Statistics 2-Column Grid (`paddingHorizontal = 16dp`, `marginTop = 10dp`)
- Separated from the under-chart caption row by a `0.5dp` full-width inset hairline (`color.divider.hairline`).
- **Required Session Scope Header Row (`height = 16dp`, `marginTop = 7dp`, `marginBottom = 3dp`, `Arrangement.SpaceBetween`, baseline-aligned, no divider below it)**:
  - **Left**: `KEY STATISTICS` (`type.statsSectionTitle`: `10.5sp` SemiBold `600`, uppercase, `LS +0.4sp`, `color.text.tertiary`; shortens to `STATS` on `< 345dp` Fold cover so the session date never truncates).
  - **Right**: **`Regular session · <EEE MMM d>`** (`type.statsSessionLabel`: `11.5sp` Medium `500` `tnum`, `color.text.secondary`) — explicitly scopes `Open`, `Prev Close`, `Day High`, `Day Low`, and `Volume` to their official regular trading session across **every** market state:
    - Active `OVERNIGHT` (Sun Dec 6) / `WEEKEND` / `PRE_MARKET` (Mon morning): **`Regular session · Fri Dec 4`**
    - Active `REGULAR` / `AFTER_HOURS` / `PAUSED` (Mon Dec 7): **`Regular session · Mon Dec 7`**
    - `HOLIDAY` (MLK Mon Jan 18, 2027): **`Regular session · Fri Jan 15`**
    - Unavailable (`SPCX`): **`Session stats unavailable`**
- 2 equal columns (`weight(1f)` each, `columnGap = 20dp`), 4 rows (`height = 33–36dp` each), separated by `0.5dp` `color.divider.hairline` rules below rows 1–3.
- Metric labels: `type.statLabel` (`13sp` Regular, `color.text.secondary`).
- Metric values: `type.statValue` (`13sp` SemiBold `tnum`, `color.text.primary`, right-aligned inside each column; `"—"` in `color.text.secondary` if missing).
- **Canonical 8 metrics** (all sourced directly from Yahoo v8 `/v8/finance/chart` response — zero additional endpoints):
  1. `Open` (`meta.regularMarketOpen` or first `1D` regular candle `open`) | `Prev Close` (`meta.chartPreviousClose` or `meta.previousClose`)
  2. `Day High` (`meta.regularMarketDayHigh` or series `max(high)`) | `Day Low` (`meta.regularMarketDayLow` or series `min(low)`)
  3. `52W High` (`meta.fiftyTwoWeekHigh`) | `52W Low` (`meta.fiftyTwoWeekLow`)
  4. `Volume` (`meta.regularMarketVolume`, compact SI `48.2M` / `1.4B` / `842K`) | `Exchange` (`meta.exchangeName` / `meta.fullExchangeName`, e.g. `NASDAQ`)
- **Footer Attribution (`marginTop = 10dp`, `paddingBottom = 24dp` inside `safeDrawingPadding()`, or `24dp + navigationBars`)**:
  - `"Data via Yahoo Finance · Delayed up to 15 min · Pull to refresh"` (or `"Yahoo Finance · Pull to refresh"` / localized equivalent in [language.md](language.md) §4.6), `11.5sp` Regular (`LH 15.5sp`, `maxLines = 2`), `color.text.tertiary` / `secondary`, centered. **Never clip** at the bottom of any portrait or landscape viewport: must be either fully visible above the fold or cleanly scrollable with the full `24dp` bottom clearance (`16dp` in compact 2-column landscape right pane).

---

## 3. Yahoo Finance v8 Chart API Mapping

Reuses the existing `YahooSession` (cookie + crumb authentication) and `query1.finance.yahoo.com` → `query2.finance.yahoo.com` failover in `Yahoo.kt`.

Endpoint pattern:
```text
https://query1.finance.yahoo.com/v8/finance/chart/{symbol}?range={range}&interval={interval}&includePrePost={true|false}
```

### 3.1 Range Chip → Yahoo Parameter Mapping

| Chip | Range Context Label | Yahoo `range` | Yahoo `interval` | `includePrePost` | Expected Candles | X-Axis Label Format | Notes |
|---|---|---|---|---|---|---|---|
| **`1D`** | `Today` / `At close · <EEE MMM d>` | `1d` | `5m` *(roll up to `15m` if `> 80` bars)* | `true` | `26–78` (rolled to `~45–64` w/ ext.) | `9 PM`, `4 AM`, `9:30`, `4 PM`, `8 PM` (`ET`) | Uses per-ticker resolved schedule (`9 PM D-1 → 8 PM D` for US 23/5; `meta.currentTradingPeriod` fallback only) for session zones & open/close markers; draws dotted `chartPreviousClose` line |
| **`1W`** | `Past Week` | `5d` | `30m` | `false` | `~65` | `Mon`, `Tue`, `Wed`, `Thu`, `Fri` | 5 trading sessions × 13 half-hour candles |
| **`1M`** | `Past Month` | `1mo` | `1d` | `false` | `~21–23` | `Nov 12`, `Nov 19`, `Nov 26`, `Dec 3` | Classic daily K-line (~9dp bodies) |
| **`3M`** | `Past 3 Months` | `3mo` | `1d` | `false` | `~63` | `Sep`, `Oct`, `Nov` | Crisp daily K-line (~3.3dp bodies) |
| **`1Y`** | `Past Year` | `1y` | `1wk` | `false` | `~52` | `Jan`, `Apr`, `Jul`, `Oct` | Weekly K-line (~4.0dp bodies); avoids illegible 252-bar compression |
| **`5Y`** | `Past 5 Years` | `5y` | `1mo` | `false` | `~60` | `'22`, `'23`, `'24`, `'25`, `'26` | Monthly K-line (~3.5dp bodies) |

### 3.2 Response Parsing Rules (`chart.result[0]`)
- **Metadata (`meta`)**:
  - `regularMarketPrice`, `chartPreviousClose` (fallback `previousClose`), `currency`, `exchangeName` / `fullExchangeName`, `longName` / `shortName`
  - `regularMarketDayHigh`, `regularMarketDayLow`, `regularMarketVolume`, `fiftyTwoWeekHigh`, `fiftyTwoWeekLow`
  - `currentTradingPeriod.pre.{start,end}`, `currentTradingPeriod.regular.{start,end}`, `currentTradingPeriod.post.{start,end}` (Unix seconds)
  - Optional extended-hours quote fields if present in `meta` (`postMarketPrice`, `preMarketPrice`) — or derive extended price from the latest non-null candle whose `timestamp > regular.end` (After Hours) or `timestamp < regular.start` (Pre-Market).
- **OHLCV Series (`timestamp[]` + `indicators.quote[0]`)**:
  - Zip `timestamp[i]`, `open[i]`, `high[i]`, `low[i]`, `close[i]`, `volume[i]`.
  - **Null sanitization**:
    1. Drop indices where `close[i] == null` (or non-finite / `<= 0`).
    2. If `close[i]` is valid but `open[i]` is `null`, coerce `open = previousValidClose ?: close`.
    3. Coerce `high = max(high ?: close, open, close)` and `low = min(low ?: close, open, close)` so wicks never invert or drop below the body.
    4. Treat `volume[i] == null` or `< 0` as `0L`.
  - **Session classification (`1D`)**:
    - `PRE` if `timestamp < regular.start`
    - `POST` if `timestamp > regular.end`
    - `REGULAR` otherwise

---

## 4. Empty, After-Hours, Market-Closed & Error States

| State | Trigger | Header & Chips Treatment | Chart Area & Statistics Treatment |
|---|---|---|---|
| **Unavailable / Unlisted Ticker (`SPCX`)** | Yahoo returns 404, `error.code == "Not Found"`, or `result == null` | Ticker (`SPCX`) + company name shown; Watchlist pill remains active (can remove/add); Hero price = `"—"` (`color.text.secondary`); Change line = `"Quote unavailable"`; Range chips visible in disabled state (`color.chip.disabledText`, non-interactive) | Rounded container (`radius = 14dp`, `color.bg.surface`, `0.5dp` `color.divider.hairline`) with subtle centered dashed horizon line, `28dp` muted candlestick icon, title **`"Chart Data Unavailable"`** (`15sp` SemiBold), subtitle **`"Yahoo Finance does not provide market quotes or candlestick history for <SYMBOL>."`** (`13sp` Regular, `color.text.secondary`), and `[Retry]` pill (`48dp` target). All Key Statistics show `"—"`. Never show `$0.00`, `NaN`, or `-100.00%`. |
| **Overnight (`1D` — Sun–Thu `9:00 PM D-1 → 3:55/4:00 AM D`)** | Active 23/5 overnight session (e.g. Sun `10:48 PM EST` = `Mon Dec 7 trading day`) | Hero price shows official regular close (`At close · Fri Dec 4`) + official delta; Line 3 shows `[☾ Overnight]` + live extended price + delta; Line 4 shows **`Mon Dec 7 trading day · Sun 10:48 PM EST`**; header shows `Schedule: US 23/5 · Nasdaq` | Plot spans trade date `D` (`9 PM D-1 → 8 PM D`) with `OVERNIGHT` LEFT-most, `PRE`, `REGULAR`, `POST`. Real Nasdaq last-sale points draw inside `OVERNIGHT`; OHLC strip shows `O — H — L — C —` \| `No candles · 1D`; **zero floating box over the plot**. Under-chart left caption shows `Nasdaq last sale · through <h:mm a>` (amber SemiBold `● Nasdaq last sale · through 9:02 PM` if `> 10 min` behind header quote, or `No overnight chart data yet` if 0 points + quiet bottom-left corner hint); right side shows session legend. Key Statistics carries `Regular session · Fri Dec 4`. |
| **Pre-Market / After Hours (`1D`)** | Active US extended hours (`4:00–9:30 AM` or `4:00–8:00 PM`) | Hero price displays official regular close (`At close · <EEE MMM d>`) + official delta; Line 3 displays `[☀ Pre-Market]` or `[◐ After Hours]` chip + extended price + delta; Line 4 displays **`<EEE MMM d> trading day · <EEE h:mm a z>`** (e.g. `Fri Dec 4 trading day · Fri 7:59 PM EST`) | Plot spans `9 PM D-1 → 8 PM D`: left-most `OVERNIGHT` (real trace if present, else subtle bottom-left `"No overnight prints"`), `PRE` (cyan), unshaded `REGULAR`, `POST` (violet). OHLC strip shows latest candle (`Candle · <time>`); Key Statistics carries `Regular session · <EEE MMM d>`. |
| **Daily Pause (`8:00 – 9:00 PM ET`, Mon–Thu)** | Inter-day settlement boundary between trade dates `D` and `D+1` | Hero price displays official regular close (`At close · Mon Dec 7`); Line 3 displays `[Market closed]` + **`Mon 8:30 PM EST`**; Line 4 shows **`Paused · Tue Dec 8 trading day starts 9:00 PM tonight`** | Displays completed trading day `D` (`9 PM D-1 → 8 PM D`) with **`8dp` right-edge `45°` hatched termination strip** flush along `8:00 PM` (pause is never embedded inside `1D`). OHLC strip shows latest candle (`Candle · 7:45 PM`); under-chart caption shows `[hatch] 8–9 PM pause` + legend; Key Statistics carries `Regular session · Mon Dec 7`. |
| **Holiday / Weekend — Prior Session Data** | US holiday daytime (e.g., MLK Day Mon Jan 18, 2027) or weekend when `1D` returns the most recent completed trading day's candles | Header shows official closing price + delta + `"At close · Fri Jan 15"`; Line 3 displays `[Market closed]` chip + **`MLK Day · Mon 2:00 PM EST`** (or `Weekend · Sat 2:00 PM EST`); Line 4 uses exact §4.2 reopen string (e.g. **`Holiday · Tue Jan 19 trading day starts 9:00 PM tonight`**, **`Mon Dec 7 trading day starts Sun 9:00 PM`**) | Renders the last completed trading day `D` (`9 PM D-1 → 8 PM D`) with no pause edge strip, subtle bottom-left `"No overnight prints"` if empty, OHLC strip showing latest candle (`Candle · Fri 7:45 PM`), under-chart caption `MLK Day · US markets closed` + legend, and Key Statistics header `Regular session · Fri Jan 15`. |
| **Market Closed — Empty `1D` Candles** | Pre-open reset or holiday where quote exists (`regularMarketPrice != null`) but `1D` OHLC array has `0` valid candles | Header displays valid last price & change + `"Market closed"` sub-line; all 6 range chips stay enabled | Centered chart notice inside responsive `chartTotalHeightDp` plot frame: **`"Market closed"`** (`15sp` SemiBold) + **`"No intraday candles yet. Switch to 1W or 1M to view recent sessions."`** (`13sp` Regular, `color.text.secondary`) + quick-action **`[View 1W]`** pill (`48dp` target, switches directly to `1W`). |
| **Specific Range Unavailable** | Selected range (e.g., `5Y` on a recent IPO or thin symbol) returns `0` valid OHLC candles | Header & other range chips stay interactive; active chip remains highlighted | Centered chart notice: **`"No candlestick data for <RANGE>"`** + **`[Switch to 1M]`** pill. |
| **Initial Loading (Cold Cache)** | Opening Detail for a ticker with `Loading && candles.isEmpty()` (optional `100ms` cache-hit debounce) | Show ticker, company name, schedule, and cached Watchlist price/delta immediately at full opacity | **Light structural skeleton (§2.4.2)** directly on transparent `color.bg.canvas` (never an opaque blank grey box): faint gridlines + neutral ghost-candle wave (`color.chart.skeletonBar`) + volume/axis pill stubs + soft clipped `1200ms` sweep (static if reduced motion) + stat value stubs. Tear down on frame 1 when data is ready and fade live chart in over **`160ms`** (`0ms` reduced motion). **Never show after data-ready.** |
| **Range Switch Loading** | Tapping a different chip (`1D` → `1Y`) | Active chip updates immediately; header keeps current quote until new range resolves | Existing candles dim to `alpha = 0.45` with `2dp` `color.accent.interactive` linear progress indicator along top edge of plot. |
| **Network Error / Offline** | Request fails with IOException | If cached range data exists, keep candles visible + compact warning strip (`color.status.warningBg` / `warningText`): `"Offline · Showing cached chart"` + `"Retry"`. If no cached candles exist, show centered `"Couldn't load chart data"` + `[Retry]` pill (`48dp` target). | Never display raw HTTP codes, exceptions, or JSON stack traces. |

---

## 5. `invertGainLoss` Color Inversion Behavior

The global **Invert Gain / Loss Colors** setting applies synchronously to every semantic color on the Stock Detail screen:

| Element | `invertGainLoss = false` (Default) | `invertGainLoss = true` (Inverted) | Sign Prefix Rule |
|---|---|---|---|
| **Positive header delta (`> 0`)** | `color.market.green.text` (`#30D158` D / `#248A3D` L) | `color.market.red.text` (`#FF453A` D / `#D70015` L) | Always `+` (never flipped) |
| **Negative header delta (`< 0`)** | `color.market.red.text` (`#FF453A` D / `#D70015` L) | `color.market.green.text` (`#30D158` D / `#248A3D` L) | Always `-` (never flipped) |
| **Extended-hours delta** | Same semantic mapping as header delta | Swapped green ↔ red | Always `+` / `-` |
| **Bullish candle (`close >= open`)** | `color.candle.green.{body,wick,volume}` | `color.candle.red.{body,wick,volume}` | N/A |
| **Bearish candle (`close < open`)** | `color.candle.red.{body,wick,volume}` | `color.candle.green.{body,wick,volume}` | N/A |
| **Doji (`open == close`)** | Bullish if `close >= prevClose`, else `color.candle.doji` | Inverted bullish if `close >= prevClose`, else `color.candle.doji` | `0.00 (0.00%)` stays neutral |
| **Watchlist `"✓ Watchlist"` checkmark** | Always `color.market.green.stroke` (`#30D158` D / `#248A3D` L) — status indicator, **NOT** market polarity | Unchanged (status checkmarks are never inverted) | N/A |

---

## 6. Navigation & State Preservation Contract

| Entry Point | Action | Presentation & Back Label | Return / State Behavior |
|---|---|---|---|
| **Stock List row** | Tap row (any ticker, including unavailable `SPCX`) | Full-screen overlay (`slide-in` / `fade`); Back label = `"Stocks"` | Pressing Back or `< Stocks` dismisses Detail and restores exact Stock List scroll position without reloading the list. If Watchlist membership changed inside Detail, Watchlist updates live. |
| **Stock List percent capsule** | Optional direct tap on the right `74×24dp` `%` capsule | Does not navigate; toggles `% Change` ↔ `Point Change` across rows (or if single row-click is preferred, tapping anywhere on row opens Detail — row tap opening Detail takes precedence) | Preserves classic iOS Stocks quick toggle without blocking row navigation. |
| **Search result / Suggested row** | Tap left/body area of any Search result or Suggested ticker row | Opens this **same Stock Detail** screen; Back label = `"Search"` | Pressing Back or `< Search` returns to the Search overlay with the user's exact query text, cursor, and result list preserved (never clears Search). Watchlist pill state (`+ Watchlist` / `✓ Watchlist`) stays synced with the Search row's `+` / `Added` badge. |
| **Search trailing `+` button** | Tap circular `+` button (`48dp` target) | Stays in Search, adds ticker immediately, shows `"Added <SYMBOL> to your watchlist [View]"` snackbar (per [round2-conformance.md](round2-conformance.md) §3) | Tapping `View` dismisses Search and scrolls Stock List to `<SYMBOL>` (or opens Detail). |

---

## 7. Responsive Ergonomics & Accessibility

- **Samsung Galaxy Z Fold Cover Screen (`~320–345dp` width)**:
  - Outer horizontal padding tightens from `16dp` to `12dp`; Y-axis gutter tightens from `48dp` to `44dp` (`plotWidth >= 252dp`).
  - Range chips tighten `minWidth` to `40dp` (`paddingHorizontal = 6dp`) so all 6 chips (`1D`–`5Y`) stay visible in one row without clipping.
  - Hero price scales cleanly (`32sp` on `< 340dp` if price has `>= 7` digits).
- **Single-Pane Landscape Phone & Wide-but-Short Windows (`paneHeightDp < 440dp && paneWidthDp >= 600dp`, e.g., `852 × 393 dp`)**:
  - Automatically switches to the **2-Column Landscape Single-Pane** layout (§2.4.1): compact `44dp` top bar, left `64%` column with inline price/session + range chips + `160dp` chart + caption, right `36%` column with `KEY STATISTICS` + all 8 rows visible without scrolling.
- **Short & Narrow Multi-Window (`paneHeightDp < 440dp && paneWidthDp < 600dp`)**:
  - Stays single-column vertical with clamped `160dp` chart floor and smooth vertical scrolling to Key Statistics.
- **Fold Inner Screen / Tablet (`>= 600dp` width & `>= 480dp` height)**:
  - Runs inside the Two-Pane right detail pane ([two-pane.md](two-pane.md)) with `chartTotalHeightDp = 32dp + clamp(160dp, round(0.30 × paneHeightDp), 296dp)` and content constrained to `maxWidth = 760dp` centered on ultra-wide `> 1200dp` displays.
- **Accessibility**:
  - Every interactive control (`< Back`, Watchlist pill, `1D`..`5Y` chips, `[Retry]`, `[View 1W]`) enforces minimum `48dp × 48dp` touch targets.
  - Contrast: Primary text `21:1`, secondary text `>= 5.25:1`, extended-hours text `>= 5.8:1`, light candle green (`#248A3D`) `4.4:1` and red (`#D70015`) `5.6:1` on `#FFFFFF`.
  - TalkBack summary on chart container announces: `"Candlestick chart for <SYMBOL>, <RANGE> range, open <O>, high <H>, low <L>, close <C>"` (or `"Chart data unavailable for <SYMBOL>"`).
  - Supports **Pull-to-Refresh** (`PullToRefreshBox`) on the vertically scrollable detail content to re-fetch quote and active range candlesticks immediately.
