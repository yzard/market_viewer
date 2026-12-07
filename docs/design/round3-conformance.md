# Round 3 Design Conformance Checklist — US 23/5 Sessions, Trade Dates & Per-Ticker Schedules

Authoritative implementation targets for **US 23/5 equities trading** (effective Sunday, Dec 6, 2026 `9:00 PM ET`), **per-ticker resolved schedules**, **official trade-date rules (`9:00 PM D-1 → 8:00 PM D`)**, and US market holidays/early-close days in `info.zhuoyin.marketviewer`.

Cross-references:
- Master session & trade-date spec: [sessions.md](sessions.md)
- Engineering schedule model & regulatory sources: `docs/market-schedule.md`
- Design tokens: [tokens.md](tokens.md) · [tokens.json](tokens.json)
- Stock Detail & Watchlist specs: [detail.md](detail.md) · [design-spec.md](design-spec.md) · [widgets.md](widgets.md)
- Reference mockups (`@2x` PNGs under `mockups/png/`): `detail-overnight-dark`, `detail-overnight-light`, `detail-paused-dark`, `detail-holiday-light`, `list-overnight-dark`, `widget-4x4-overnight-dark`.

---

## 1. Per-Ticker Resolved Schedule & Trade-Date Engine (`America/New_York`)

- [ ] **Schedule first, then draw**: Before charting or classifying sessions, resolve each ticker's trading schedule from its listing exchange and venue rules — **never hard-code `4 AM – 8 PM`**:
  - **US NMS stocks & ETFs** (`NMS`, `NGM`, `NCM`, `NYQ`, `PCX`, `ASE`, `BTS`, `BATS`, `ARCX`): All US NMS securities are eligible overnight on NYSE Arca & Nasdaq 23/5 (including NYSE-listed names).
    - **Nasdaq (`NMS`/`NGM`/`NCM`)**: Overnight `9:00 PM (D-1) – 3:55 AM (D)` (handle `3:55–4:00 AM` venue handoff smoothly under `OVERNIGHT` without flashing `"Paused"`).
    - **NYSE / Arca (`NYQ`/`PCX`/`ASE`/`BTS`)**: Overnight `9:00 PM (D-1) – 4:00 AM (D)`.
    - Common US 23/5 windows: `PRE_MARKET` `4:00–9:30 AM`, `REGULAR` `9:30 AM–4:00 PM` (`1:00 PM` early close), `AFTER_HOURS` `4:00–8:00 PM` (`5:00 PM` early close), `PAUSED` `8:00–9:00 PM` Mon–Thu (`5:00–9:00 PM` early close), `WEEKEND_CLOSED` Fri `8:00 PM` → Sun `9:00 PM` (or Mon `9:00 PM` before Mon holiday).
  - **Non-US & non-equity venues** (`.TO`, `.L`, crypto `*-USD`, futures `=F`): Use that venue's own schedule, timezone, and holidays.
  - **Fallback only**: Use Yahoo `meta.currentTradingPeriod` only when the ticker's exchange is unrecognized.
- [ ] **Official Trade-Date Rule** (NYSE Arca RM-26-08, NYSE Extended Hours FAQ, Nasdaq Global Trading Hours FAQ):
  - `9:00 PM – 11:59:59 PM ET` on calendar day `D-1` → **trade date `D`** (Sunday `9:00 PM ET` = Monday's trade-date open).
  - `12:00 AM – 8:00 PM ET` on calendar day `D` → **trade date `D`**.
  - `1D` chart for trading day `D` spans **`9:00 PM (D-1)` through `8:00 PM (D)`**.
  - Daily candles, week ranges, and multi-session groupings key on **trade date `D`**, never calendar date.
- [ ] **Official NYSE / Nasdaq Holiday & Early-Close Calendar**:
  - Mon–Thu holidays (`MLK Day`, `Presidents' Day`, `Memorial Day`, `Juneteenth`, `Labor Day`, `Thanksgiving`, mid-week `New Year's`/`July 4`/`Christmas`): closed daytime, **reopens `9:00 PM ET` holiday evening** for next trade date (`"Holiday · resumes 9:00 PM"`). Sunday night prior to a Monday holiday stays closed.
  - Friday holidays (`Good Friday`, Fri-observed `July 4`/`Christmas`/`New Year's`): follow weekend pattern — closed Thu `8:00 PM` → **Sun `9:00 PM ET`** (`"Holiday · resumes Sun 9:00 PM"`).
  - Early-close days (`July 3`, `Day after Thanksgiving`, `Dec 24`): regular closes `1:00 PM ET`, display **`"Early close 1:00 PM"`** amber chip during Pre-Market & Regular.

---

## 2. Official OHLC Invariant & Data Caveat

- [ ] **Regular-session OHLC & official close stay regular-only**: Never overwrite hero regular price, official close, official `%` change, or Key Statistics (`Open`, `Prev Close`, `Day High`, `Day Low`, `Volume`) with `Overnight`, `Pre-Market`, or `After Hours` prints.
- [ ] **Extended delta formula**: Compute `extendedChange = extendedPrice - regularMarketClose` and `extendedChangePercent = (extendedChange / regularMarketClose) * 100`. Honor global `invertGainLoss` (colors swap green ↔ red; `+`/`-` signs never flip).
- [ ] **Overnight quote separation**: Fetch overnight quote (`price`, `change`, `changePercent`, `timestamp`) from the secondary quote endpoint; keep `/v8/finance/chart` strictly for OHLCV candles.
- [ ] **Zero fabricated candles**: Never synthesize, flat-fill, or interpolate overnight candles when `/v8/finance/chart` returns no overnight bars. During Sunday overnight (e.g. `Sun Dec 6 9:17 PM EST`), do **not** plot Friday's candles inside Monday's `1D` chart.

---

## 3. Stock Detail Header, Schedule Line, Trade-Date Label & Session Chips (Dark & Light)

- [ ] **Per-Ticker Schedule Line** (directly beneath Company Name, `marginTop = 3dp`):
  - `11.5sp` Medium, `color.text.tertiary`: **`Schedule: US 23/5 · Nasdaq`** (`NVDA`, `QQQ`, `IBKR`, `AMD`, `AAPL`, `GOOG`, `AMZN`, `META`, `TSLA`), **`Schedule: US 23/5 · NYSE Arca`** (`VOO`, NYSE-listed NMS names), or non-US venue schedule (`Schedule: TSX · 9:30 AM–4:00 PM ET`, `Schedule: Crypto · 24/7`). Omit on unavailable tickers (`SPCX`).
- [ ] **Official Regular Line**:
  - Hero price (`36sp` Bold `tnum`) = official regular price (e.g. `138.81`).
  - Delta line (`15sp` SemiBold `tnum`) + close context = **`"Today"`** during `REGULAR`; **`"At close · <EEE MMM d>"`** outside regular hours (e.g. `-11.76 (-7.81%)  At close · Fri Dec 4`).
- [ ] **Secondary Extended / Session Status Line** (`marginTop = 7dp`, `FlowRow` wrapping on `< 345dp` Fold cover):
  - Chip geometry: `height = 20dp`, `radius = 6dp`, `paddingHorizontal = 7dp`, `0.5dp` `chipBorder`, `11sp` SemiBold `chipText`, `10dp` leading vector glyph (`marginEnd = 4dp`).
  - Exact chip tokens (`tokens.json` `color.*.session.*`):

| State | Chip Label | Dark (`chipBg` / `chipBorder` / `chipText`) | Light (`chipBg` / `chipBorder` / `chipText`) | Exact Trailing Text |
|---|---|---|---|---|
| **Overnight** | `Overnight` (+ moon) | `#295E5CE6` / `#407D7AFF` / `#9E9BFF` | `#144845C7` / `#334845C7` / `#4338CA` | `138.07  -0.74 (-0.53%) · 9:17 PM EST` |
| **Pre-Market** | `Pre-Market` (+ sun) | `#2432ADE6` / `#405AC8FA` / `#64D2FF` | `#140071A4` / `#330071A4` / `#006B9A` | `<price>  <delta> · <h:mm AM EST>` |
| **After Hours** | `After Hours` (+ twilight) | `#24A277FF` / `#40A277FF` / `#BF94FF` | `#146001D2` / `#336001D2` / `#6001D2` | `<price>  <delta> · <h:mm PM EST>` |
| **Daily Pause** | `Market closed` | `#2C2C2E` / `#14FFFFFF` / `#AEAEB2` | `#EFEFF4` / `#0F000000` / `#5A5A5E` | **`Paused · resumes 9:00 PM`** `· 8:30 PM EST` |
| **Mon–Thu Holiday** | `Market closed` | `#2C2C2E` / `#14FFFFFF` / `#AEAEB2` | `#EFEFF4` / `#0F000000` / `#5A5A5E` | **`Holiday · resumes 9:00 PM`** |
| **Fri Holiday** | `Market closed` | `#2C2C2E` / `#14FFFFFF` / `#AEAEB2` | `#EFEFF4` / `#0F000000` / `#5A5A5E` | **`Holiday · resumes Sun 9:00 PM`** |
| **Weekend** | `Market closed` | `#2C2C2E` / `#14FFFFFF` / `#AEAEB2` | `#EFEFF4` / `#0F000000` / `#5A5A5E` | **`Resumes Sun 9:00 PM`** |
| **Early Close** | `Early close 1:00 PM` (+ clock) | `#2C2210` / `#40FFD60A` / `#FFD60A` | `#FFF7E6` / `#339A6700` / `#8A5A00` | `US markets close at 1:00 PM EST` *(or inline alongside Pre-Market)* |

- [ ] **Trade-Date Header Label** (`marginTop = 5dp` beneath secondary status line):
  - Always visible during **`OVERNIGHT`**: `5dp` indigo indicator dot + **`<EEE MMM d> trading day`** (e.g., **`Mon Dec 7 trading day`** during Sunday Dec 6 overnight), `12sp` Medium `color.text.secondary`.
  - During `PAUSED` / `HOLIDAY` / `WEEKEND_CLOSED`: show compact next-open context (e.g., `Mon Dec 7 completed · Tue Dec 8 opens 9:00 PM ET`).

---

## 4. `1D` Candlestick Chart (`9:00 PM D-1 → 8:00 PM D`), Open/Close Markers & Pause Edge Treatment

- [ ] **Left-to-Right Schedule Layout (`1D` only, full height `0..224dp` spanning candles + volume)**:
  - Trading day `D` spans **`9:00 PM (D-1)` through `8:00 PM (D)`** (`23h`, proportionally mapped across `plotWidth`):
    1. **`OVERNIGHT` (LEFT-most, `30.4%`)**: `9:00 PM (D-1)` → `3:55 AM` (Nasdaq) / `4:00 AM` (Arca). Fill `color.session.overnight.chartBg` (`#145E5CE6` D / `#0F4845C7` L), right dashed boundary (`0.75dp`, `2.5/2.5dp`), top label `OVERNIGHT`.
    2. **`PRE` (`23.9%`)**: `4:00 AM` → `9:30 AM`. Fill `color.session.preMarket.chartBg`, right **`9:30` Regular Open marker** (`0.75dp` dashed `preMarket.chartDivider`), top label `PRE`.
    3. **`REGULAR` (`28.3%`)**: `9:30 AM` → `4:00 PM` (`1:00 PM` early close). Pure unshaded canvas (`#000000` D / `#FFFFFF` L), candles at `alpha = 1.0`, framed by **`9:30` Open** and **`4 PM` (`1 PM`) Close** markers.
    4. **`POST` (RIGHT-most, `17.4%`)**: `4:00 PM` → `8:00 PM` (`1:00–5:00 PM` early close). Fill `color.session.afterHours.chartBg`, left **`4 PM` Regular Close marker** (`0.75dp` dashed `afterHours.chartDivider`), top label `POST`. Extended candles render at `alpha = 0.88`.
- [ ] **Sunday / Active Overnight with 0 Overnight Candles**:
  - Highlight only the elapsed overnight segment so far (`9:00 PM → current time`) with a `1.25dp` solid indigo vertical "now" marker + top dot inside the left-most `OVERNIGHT` band.
  - Leave upcoming `PRE`, `REGULAR`, `POST` zones empty (softened `0.65` relative tint) with open/close dashed markers visible.
  - Render truthful prior regular-close dotted horizontal reference line (`138.81`) and `O — H — L — C —` readout (`Mon Dec 7 · 1D`).
  - Render centered honest caption **`"No overnight chart data yet"`** (+ subtle sub-line `"Live quote 138.07 · Regular opens 9:30 AM ET"`). Hide automatically if overnight candles exist (and draw Sunday 9 PM bar as Monday's first bar at `x = 0`).
- [ ] **`8:00–9:00 PM` Daily Pause Boundary Decision**:
  - **NEVER place a `PAUSE` band inside a `1D` chart.**
  - During active `PAUSED` (`8:00–9:00 PM` Mon–Thu), display the completed trading day `D` (`9 PM D-1 → 8 PM D`) with an **`8dp` right-edge `45°` hatched termination strip** (`color.session.paused.hatchBg` + `1.0dp` `hatchStroke` @ `6.0dp` spacing) flush along the `8:00 PM` right border.
- [ ] **Holiday / Weekend Last Session Context**: Render the last completed trading day `D` (`9 PM D-1 → 8 PM D`) with no pause edge strip; OHLC right-hand label reads **`"Last session · <EEE MMM d>"`** (e.g. `Last session · Fri Jan 15`).
- [ ] **X-Axis & Legend**:
  - Boundary-aligned ticks matching the resolved schedule: **`9 PM`**, **`4 AM`**, **`9:30`**, **`4 PM`**, **`8 PM`** (early close: `1 PM`, `5 PM`; compact `9p`/`4a`/`9:30`/`4p`/`8p` on `< 345dp`) + subtle **`ET`** unit label under the Y-axis gutter (`10sp` Medium, `color.text.tertiary`).
  - Compact `18dp` legend strip below X-axis (`1D` only) ordered left-to-right: **`Overnight`**, **`Pre`**, **`Post`** (`8×8dp` swatches, `r = 2dp`; no `Pause` swatch inside `1D`) + optional right-aligned context note (`Sun 9 PM – Mon 8 PM` / `8–9 PM pause` / `MLK Day · US markets closed`).

---

## 5. Watchlist & Home-Screen Widgets

- [ ] **Official Regular Price & Capsule Preserved**: Both Watchlist (`68dp` rows) and Widgets (`2×2` = 3 rows, `2×4` = 3 rows, `4×4` = 6 rows) continue rendering official regular close price, regular `%` capsule, and regular `1D` sparkline — never swapping to extended prices or increasing row height.
- [ ] **Watchlist Header Session Strip** (`24dp` height above header hairline):
  - Hidden during normal `REGULAR` hours.
  - Shows `[☾ Overnight]` / `[☀ Pre-Market]` / `[◐ After Hours]` + `<h:mm a EST/EDT> · At close prices`.
  - Shows `[Paused]` + `Resumes 9:00 PM EST` during Mon–Thu `8–9 PM` pause.
  - Shows **`[Market closed]` ONLY on weekends and US holidays** (`Holiday · resumes 9:00 PM` or `Resumes Sun 9:00 PM`).
- [ ] **Compact Per-Row Session Glyph**:
  - Render `11dp` (Watchlist) / `9.5dp` (`2×4` & `4×4` widget `W3/W4`; omitted on `2×2 W1/W2`) vector glyph inline after ticker (`marginStart = 5dp` list / `4dp` widget) **only for tickers with an active extended/overnight quote** (`moon` indigo, `sunrise` cyan, `twilight` violet). Omit on unavailable `SPCX`, tickers without off-hours prints, and during Regular/Paused/Closed.
- [ ] **`4×4` Widget Header Tag**:
  - During extended/overnight: place `17dp`-tall pill `[☾ Overnight]` (`W4 >= 290dp`) or `18×17dp` icon-only `[☾]` (`W3 240–289dp`) immediately left of `9:17 PM ↻` (`6dp` gap).
  - On weekend/holiday ONLY: quiet neutral `Closed` micro tag (`color.session.closed.*`); on `2×2`/`2×4` show `Closed · 9:17 PM` in the scrollable footer.

---

## 6. Refresh Scheduler (`1 min` / `5 min` 23/5 Windows)

- [ ] **Open windows (eligible for `1m` / `5m` polling)**: `OVERNIGHT`, `PRE_MARKET`, `REGULAR`, and `AFTER_HOURS` (per resolved schedule).
- [ ] **Overnight optimization (`9:00 PM D-1 – 3:55/4:00 AM D`)**:
  - Foreground: poll **quote endpoint only** at user's `1m` / `5m` cadence when `/v8/finance/chart` returns no overnight bars for trade date `D`.
  - Background widgets: coalesce `1m` → `5m` during `Overnight` to protect battery, restoring full `1m` at `4:00 AM ET` Pre-Market.
- [ ] **Closed / Paused backoff**:
  - `PAUSED` (`8:00–9:00 PM ET` Mon–Thu inter-day boundary): run 1 settlement sync at `8:02 PM ET`, then sleep until `9:00 PM ET` trade-date rollover.
  - `WEEKEND_CLOSED` & `HOLIDAY_DAYTIME` / `HOLIDAY_FRIDAY`: run 1 final post-close sync, then suspend `1m`/`5m` polling until the next scheduled `9:00 PM ET` resume boundary.
- [ ] **Manual refresh override**: Pull-to-refresh, `••• → Refresh Now`, and widget `↻` always execute immediately in every state.
