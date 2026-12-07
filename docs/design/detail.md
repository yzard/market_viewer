# Stock Detail & Candlestick (K-Line) Specification — `market_viewer`

Authoritative layout, geometry, Yahoo Finance v8 data mapping, interaction, and state specification for the **Stock Detail** screen in `info.zhuoyin.marketviewer` (Android, Kotlin + Jetpack Compose). All visual tokens are defined in [tokens.md](tokens.md) and [tokens.json](tokens.json).

Mockups:
- 1D Intraday (Dark / Light): [detail-dark-1d.html](mockups/detail-dark-1d.html) · [detail-light-1d.html](mockups/detail-light-1d.html)
- 1Y Long Range (Dark / Light): [detail-dark-1y.html](mockups/detail-dark-1y.html) · [detail-light-1y.html](mockups/detail-light-1y.html)
- Unavailable / Closed State: [detail-unavailable.html](mockups/detail-unavailable.html)

---

## 1. Visual Direction & Screen Anatomy (`393 × 852 dp` Reference)

The Stock Detail screen continues the exact **iOS Stocks** aesthetic established on the Stock List: pure `#000000` OLED dark canvas (`#FFFFFF` light canvas), high-contrast tabular numerals (`fontFeatureSettings = "tnum"`), hairline `0.5dp` rules, neutral elevated range chips that never compete visually with green/red candlesticks, and a flat 2-column Key Statistics grid below the chart.

```text
+-------------------------------------------------------+  Status Bar (WindowInsets.statusBars)
| < Stocks                                [✓ Watchlist] |  Top Nav Bar (52dp)
+-------------------------------------------------------+
| NVDA   NASDAQ · USD                                   |  Ticker (28sp Bold) + Exchange (12sp SemiBold)
| NVIDIA Corporation                                    |  Company Name (14sp Regular)
| ----------------------------------------------------- |  0.5dp hairline (inset 16dp)
| 142.88                                                |  Hero Price (36sp Bold tnum)
| +3.84 (+2.76%)  Today                                 |  Delta (15sp SemiBold tnum) + Range context
| [After Hours] 143.42  +0.54 (+0.38%) · 5:48 PM EST    |  Optional extended-hours / Market closed line
|                                                       |
|  [1D]    1W     1M     3M     1Y     5Y               |  Range Chips (30dp visual / 48dp touch)
|                                                       |
| O 141.90  H 143.18  L 141.45  C 142.88       1D · 15m |  OHLC Readout Strip (20dp)
| +-------------------------------------------+ 143.50  |  <- Candlestick Pane (188dp) + Y-Axis (48dp)
| |     |   #  #     #                        | 142.00  |     4 horiz gridlines (0.5dp), dotted Prev Close,
| |  #  #  ### #  # ###  | [Post-Mkt Shade]   | 140.50  |     green/red solid bodies + round-cap wicks
| |  |     |   |  |  |   |                    | 139.00  |
| +-------------------------------------------+         |  <- 0.5dp divider
| | VOL  || ||| | |||||  | ||                 |         |  <- Volume Sub-Pane (36dp, optional)
| +-------------------------------------------+         |
|   10:00      12:00      14:00      16:00              |  <- X-Axis Time Labels (20dp)
| ----------------------------------------------------- |  0.5dp hairline
| Open         139.60  |  Prev Close            139.04  |  Key Statistics 2-Col Grid
| High         143.18  |  Low                   138.82  |  (36dp per row, 0.5dp dividers)
| 52W High     152.89  |  52W Low                75.61  |
| Volume        48.2M  |  Exchange              NASDAQ  |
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
    - On tap: removes ticker from local watchlist immediately, flips pill to State A (`+ Watchlist`), triggers widget broadcast refresh, and displays Undo snackbar `"Removed <SYMBOL> from watchlist"` with `[Undo]` action (`4000ms`, positioned `16dp + navigationBars` from bottom).

### 2.2 Header & Price Block (`paddingHorizontal = 16dp`)
- **Ticker Row (`paddingTop = 4dp`)**:
  - Ticker symbol: `type.detailTicker` (`28sp` Bold `700`, LH `32sp`, LS `-0.4sp`, `color.text.primary`), single line.
  - Exchange & Currency tag (`marginStart = 8dp`, baseline-aligned): e.g. `"NASDAQ · USD"` — `12sp` SemiBold (`600`), LH `16sp`, LS `+0.2sp`, `color.text.secondary`.
- **Company Name (`marginTop = 2dp`)**:
  - `type.detailCompany` (`14sp` Regular `400`, LH `18sp`, `color.text.secondary`), `maxLines = 2`, `TextOverflow.Ellipsis`.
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
    - `1D` → `"Today"` (or `"At close"` when market is closed)
    - `1W` → `"Past Week"`
    - `1M` → `"Past Month"`
    - `3M` → `"Past 3 Months"`
    - `1Y` → `"Past Year"`
    - `5Y` → `"Past 5 Years"`
- **Extended-Hours / Market Status Sub-Line (`marginTop = 6dp`)**:
  - Shown when `1D` is selected (or always for current session status):
    - **After-Hours / Pre-Market active** (when Yahoo `meta` provides `postMarketPrice` or `preMarketPrice`, or extended candles exist after `regular.end` / before `regular.start`):
      - Inline pill tag: `height = 20dp`, `paddingHorizontal = 7dp`, `radius = 6dp`, fill `color.chart.extendedBg` (`#14A277FF` dark / `#0F6001D2` light), text `11sp` SemiBold `color.chart.extendedText` (`#BF94FF` dark / `#6001D2` light): `"After Hours"` or `"Pre-Market"`.
      - Extended price (`marginStart = 6dp`): `type.detailExtended` (`13sp` Medium `tnum`, `color.text.primary`), e.g. `143.42`.
      - Extended delta (`marginStart = 5dp`): `13sp` SemiBold `tnum`, semantic gain/loss color (respects `invertGainLoss`), e.g. `+0.54 (+0.38%)`.
      - Optional time suffix: `12sp` Regular `tnum`, `color.text.secondary`, e.g. `· 5:48 PM EST`.
    - **Market Closed (no extended price)**:
      - `12sp` Medium, `color.text.secondary`: `"Market closed · At close 4:00 PM EST"`.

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

### 2.4 Candlestick (K-Line) Chart Module (`total height = 276dp` incl. OHLC strip)
- **OHLC Readout Strip (`height = 20dp`, `paddingHorizontal = 16dp`, `marginBottom = 4dp`)**:
  - Left: `O 141.90  H 143.18  L 141.45  C 142.88` — `type.chartOhlc` (`11.5sp` Medium `tnum`), letters `O/H/L/C` in `color.text.tertiary`, numbers in `color.text.secondary` (or `color.text.primary` while actively scrubbing a candle).
  - Right: Compact timeframe & interval indicator (`"1D · 15m"` or `"1Y · 1W"`) — `11sp` Medium `tnum`, `color.text.tertiary`.
- **Chart Canvas Container (`paddingHorizontal = 16dp`, total height `256dp`)**:
  - **Plot Area Width**: `screenWidth - 32dp (outer H-padding) - 48dp (Y-axis right gutter) = 313dp` on a `393dp` phone.
  - **Candlestick Pane**: `height = 188dp` (`topPadding = 8dp`, `bottomPadding = 8dp` inside plot so wicks never clip). Expands to `224dp` when volume data is absent.
  - **Volume Sub-Pane (Optional)**: `height = 36dp` (`topPadding = 6dp`, `bottomPadding = 2dp`), separated from candlesticks by a `0.5dp` `color.chart.grid` hairline. Includes micro `"VOL"` label (`10sp` SemiBold, `color.text.tertiary`) at top-left (`x = 2dp, y = 4dp`). Omit completely if all candle `volume` values are `null` or `<= 0`.
  - **Y-Axis Price Gutter (Right)**: `width = 48dp`, right-aligned `type.chartAxis` (`11sp` Medium `tnum`, `color.chart.axisText`), 4 evenly spaced price ticks aligned to the 4 horizontal gridlines.
  - **X-Axis Time Row (Bottom)**: `height = 20dp`, `paddingTop = 4dp`, 4–5 evenly spaced ticks aligned to vertical gridlines (`type.chartAxis`, `11sp` Medium `tnum`, `color.chart.axisText`).
- **Chart Chrome & Gridlines**:
  - **Horizontal gridlines**: 4 solid lines (`0.5dp`, `color.chart.grid`: `#1F1F22` dark / `#EBEBF0` light) spanning full plot width at `0%`, `33.3%`, `66.7%`, `100%` of the padded candlestick Y-range.
  - **Vertical gridlines**: 3–4 dashed lines (`0.5dp`, dash `2dp` / gap `3dp`, `color.chart.grid`) spanning both candlestick and volume panes.
  - **Previous-Close Reference Line (`1D` only)**: Rendered when `chartPreviousClose` is non-null and within `[minLow, maxHigh]`. Horizontal `1.0dp` dashed line (`dash = 2dp, gap = 3dp`, `StrokeCap.Round`, `color.chart.baseline`: `#59FFFFFF` dark / `#40000000` light) across plot width, with subtle right-axis label pill (`10.5sp` SemiBold `tnum`, fill `color.bg.surfaceElevated`, text `color.text.primary`) so the previous close price is immediately legible.
  - **Extended-Hours Shading (`1D` only)**: When candles exist outside `meta.currentTradingPeriod.regular.{start,end}`, shade the pre-market and/or after-hours X-interval from top of candlestick pane to bottom of volume pane using `color.chart.extendedBg`, bounded by a `0.5dp` dashed vertical line (`color.chart.extendedDivider`).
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

### 2.6 Key Statistics 2-Column Grid (`paddingHorizontal = 16dp`, `marginTop = 14dp`)
- Separated from X-axis by a `0.5dp` full-width inset hairline (`color.divider.hairline`).
- 2 equal columns (`weight(1f)` each, `columnGap = 20dp`), 4 rows (`height = 36dp` each), separated by `0.5dp` `color.divider.hairline` rules below rows 1–3.
- Metric labels: `type.statLabel` (`13sp` Regular, `color.text.secondary`).
- Metric values: `type.statValue` (`13sp` SemiBold `tnum`, `color.text.primary`, right-aligned inside each column; `"—"` in `color.text.secondary` if missing).
- **Canonical 8 metrics** (all sourced directly from Yahoo v8 `/v8/finance/chart` response — zero additional endpoints):
  1. `Open` (`meta.regularMarketOpen` or first `1D` regular candle `open`) | `Prev Close` (`meta.chartPreviousClose` or `meta.previousClose`)
  2. `Day High` (`meta.regularMarketDayHigh` or series `max(high)`) | `Day Low` (`meta.regularMarketDayLow` or series `min(low)`)
  3. `52W High` (`meta.fiftyTwoWeekHigh`) | `52W Low` (`meta.fiftyTwoWeekLow`)
  4. `Volume` (`meta.regularMarketVolume`, compact SI `48.2M` / `1.4B` / `842K`) | `Exchange` (`meta.exchangeName` / `meta.fullExchangeName`, e.g. `NASDAQ`)
- **Footer Attribution (`marginTop = 14dp`, `paddingBottom = 24dp + navigationBars`)**:
  - `"Data via Yahoo Finance · Delayed up to 15 min · Pull to refresh"` (`11.5sp` Regular, `color.text.tertiary`, centered).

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
| **`1D`** | `Today` / `At close` | `1d` | `5m` *(roll up to `15m` if `> 80` bars)* | `true` | `26–78` (rolled to `~45–64` w/ ext.) | `10:00`, `12:00`, `14:00`, `16:00` | Uses `meta.currentTradingPeriod.{pre,regular,post}` to shade extended bars; draws dotted `chartPreviousClose` line |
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
| **After-Hours / Pre-Market (`1D`)** | Yahoo `1D` returns extended-hours candles or `postMarketPrice`/`preMarketPrice` | Hero price displays regular session price + delta; sub-line below displays **`[After Hours]`** (or **`[Pre-Market]`**) badge + extended price + extended delta + timestamp | Plot shades extended-hours X-interval in `color.chart.extendedBg` separated by `0.5dp` dashed `color.chart.extendedDivider`. Extended candles render with full OHLC geometry inside the shaded region. |
| **Market Closed — Prior Session Data** | Weekend / holiday / overnight when `1D` returns the most recent completed trading day's candles | Header shows closing price + delta + `"At close"`; sub-line displays **`"Market closed · As of <Day Date, Time>"`** (`12sp` Medium, `color.text.secondary`) | Renders the last session's candlestick chart normally (with dotted previous-close line). |
| **Market Closed — Empty `1D` Candles** | Pre-open reset or holiday where quote exists (`regularMarketPrice != null`) but `1D` OHLC array has `0` valid candles | Header displays valid last price & change + `"Market closed"` sub-line; all 6 range chips stay enabled | Centered chart notice inside `256dp` plot frame: **`"Market closed"`** (`15sp` SemiBold) + **`"No intraday candles yet. Switch to 1W or 1M to view recent sessions."`** (`13sp` Regular, `color.text.secondary`) + quick-action **`[View 1W]`** pill (`48dp` target, switches directly to `1W`). |
| **Specific Range Unavailable** | Selected range (e.g., `5Y` on a recent IPO or thin symbol) returns `0` valid OHLC candles | Header & other range chips stay interactive; active chip remains highlighted | Centered chart notice: **`"No candlestick data for <RANGE>"`** + **`[Switch to 1M]`** pill. |
| **Initial Loading (Cold Cache)** | Opening Detail for a ticker with no cached candles for the active range | Show ticker, company name, and cached Watchlist price immediately if available | Shimmer skeleton bars (`color.shimmer.base` → `highlight`; static if `AnimatorDurationScale == 0`) inside the `256dp` chart box and stat value slots. Never show a blank screen or replace known header text with shimmer. |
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
- **Fold Inner Screen / Tablet (`>= 600dp` width)**:
  - Constrain content column to `maxWidth = 600dp` centered horizontally so candlesticks maintain crisp proportions rather than stretching awkwardly across `740dp`.
- **Accessibility**:
  - Every interactive control (`< Back`, Watchlist pill, `1D`..`5Y` chips, `[Retry]`, `[View 1W]`) enforces minimum `48dp × 48dp` touch targets.
  - Contrast: Primary text `21:1`, secondary text `>= 5.25:1`, extended-hours text `>= 5.8:1`, light candle green (`#248A3D`) `4.4:1` and red (`#D70015`) `5.6:1` on `#FFFFFF`.
  - TalkBack summary on chart container announces: `"Candlestick chart for <SYMBOL>, <RANGE> range, open <O>, high <H>, low <L>, close <C>"` (or `"Chart data unavailable for <SYMBOL>"`).
  - Supports **Pull-to-Refresh** (`PullToRefreshBox`) on the vertically scrollable detail content to re-fetch quote and active range candlesticks immediately.
