# Round 3 Design Conformance Checklist — US 23/5 Sessions, Trade Dates & Per-Ticker Schedules

Authoritative implementation targets for **US 23/5 equities trading** (effective Sunday, Dec 6, 2026 `9:00 PM ET`), **per-ticker resolved schedules**, **official trade-date rules (`9:00 PM D-1 → 8:00 PM D`)**, and US market holidays/early-close days in `info.zhuoyin.marketviewer`.

Cross-references:
- Master session & trade-date spec: [sessions.md](sessions.md)
- Engineering schedule model & regulatory sources: `docs/market-schedule.md`
- Design tokens: [tokens.md](tokens.md) · [tokens.json](tokens.json)
- Stock Detail & Watchlist specs: [detail.md](detail.md) · [design-spec.md](design-spec.md) · [widgets.md](widgets.md)
- Reference mockups (`@2x` PNGs under `mockups/png/`): `detail-overnight-dark`, `detail-overnight-light`, `detail-paused-dark`, `detail-holiday-light`, `list-overnight-dark`, `list-overnight-light`, `widget-4x4-overnight-dark`, `widget-4x4-overnight-light`, `widget-2x4-overnight-dark`, `widget-2x4-overnight-light`, `widget-2x2-overnight-dark`, `widget-2x2-overnight-light`.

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
  - Mon–Thu holidays (`MLK Day`, `Presidents' Day`, `Memorial Day`, `Juneteenth`, `Labor Day`, `Thanksgiving`, mid-week `New Year's`/`July 4`/`Christmas`): closed daytime, **reopens `9:00 PM ET` holiday evening** for next trade date (`"Holiday · Tue Jan 19 trading day starts 9:00 PM tonight"`). Sunday night prior to a Monday holiday stays closed (`"Holiday weekend · Tue Jan 19 trading day starts Mon Jan 18, 9:00 PM"`).
  - Friday holidays (`Good Friday`, Fri-observed `July 4`/`Christmas`/`New Year's`): follow weekend pattern — closed Thu `8:00 PM` → **Sun `9:00 PM ET`** (`"Holiday · Mon Apr 5 trading day starts Sun 9:00 PM"`).
  - Early-close days (`July 3`, `Day after Thanksgiving`, `Dec 24`): regular closes `1:00 PM ET`, display **`"Early close 1:00 PM"`** amber chip during Pre-Market & Regular, and `"Early close · After hours ends 5:00 PM ET"` during `1:00–5:00 PM`.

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

| State | Chip Label | Dark (`chipBg` / `chipBorder` / `chipText`) | Light (`chipBg` / `chipBorder` / `chipText`) | Exact Trailing Text (Line 3) | Trade-Date / Wall-Clock / Reopen Meta Line (Line 4) |
|---|---|---|---|---|---|
| **Overnight** | `Overnight` (+ moon) | `#295E5CE6` / `#407D7AFF` / `#9E9BFF` | `#144845C7` / `#334845C7` / `#4338CA` | `138.07  -0.74 (-0.53%)` | **`Mon Dec 7 trading day · Sun 10:48 PM EST`** |
| **Pre-Market** | `Pre-Market` (+ sun) | `#2432ADE6` / `#405AC8FA` / `#64D2FF` | `#140071A4` / `#330071A4` / `#006B9A` | `<price>  <delta>` | **`Mon Dec 7 trading day · Mon 7:12 AM EST`** |
| **After Hours** | `After Hours` (+ twilight) | `#24A277FF` / `#40A277FF` / `#BF94FF` | `#146001D2` / `#336001D2` / `#6001D2` | `<price>  <delta>` | **`Fri Dec 4 trading day · Fri 7:59 PM EST`** *(early close appends `· Ends 5:00 PM`)* |
| **Daily Pause** | `Market closed` | `#2C2C2E` / `#14FFFFFF` / `#AEAEB2` | `#EFEFF4` / `#0F000000` / `#5A5A5E` | **`Mon 8:30 PM EST`** | **`Paused · Tue Dec 8 trading day starts 9:00 PM tonight`** |
| **Mon–Thu Holiday** | `Market closed` | `#2C2C2E` / `#14FFFFFF` / `#AEAEB2` | `#EFEFF4` / `#0F000000` / `#5A5A5E` | **`MLK Day · Mon 2:00 PM EST`** | **`Holiday · Tue Jan 19 trading day starts 9:00 PM tonight`** |
| **Fri Holiday** | `Market closed` | `#2C2C2E` / `#14FFFFFF` / `#AEAEB2` | `#EFEFF4` / `#0F000000` / `#5A5A5E` | **`Good Friday · Fri 2:00 PM EDT`** | **`Holiday · Mon Apr 5 trading day starts Sun 9:00 PM`** |
| **Weekend** | `Market closed` | `#2C2C2E` / `#14FFFFFF` / `#AEAEB2` | `#EFEFF4` / `#0F000000` / `#5A5A5E` | **`Weekend · Sat 2:00 PM EST`** *(or `Sun 2:00 PM EST`)* | **`Mon Dec 7 trading day starts Sun 9:00 PM`** *(Sun daytime: `... starts 9:00 PM tonight`; holiday weekend: `Holiday weekend · Tue Jan 19 trading day starts Mon Jan 18, 9:00 PM`)* |
| **Early Close** | `Early close 1:00 PM` (+ clock) | `#2C2210` / `#40FFD60A` / `#FFD60A` | `#FFF7E6` / `#339A6700` / `#8A5A00` | `Closes 1:00 PM · Post ends 5:00 PM` | **`Fri Nov 27 trading day · Fri 11:00 AM EST`** |

- [ ] **Unambiguous Reopen Wording Rule** ([sessions.md](sessions.md) §4.2):
  - **NEVER** render `"<Next Day> opens 9:00 PM"` (reads as Tuesday 9 PM instead of Monday 9 PM).
  - Use `D_open == today` → `"<D_next> trading day starts 9:00 PM tonight"`, standard Sun reopen → `"<D_next> trading day starts Sun 9:00 PM"`, holiday-shifted later evening → `"<D_next> trading day starts <D_open:EEE MMM d>, 9:00 PM"`.

---

## 4. `1D` Candlestick Chart (`9:00 PM D-1 → 8:00 PM D`), Stale Overnight Feed, Unobstructed Plot & Stats/OHLC Separation

- [ ] **Left-to-Right Schedule Layout (`1D` only, full height `0..224dp` spanning candles + volume)**:
  - Trading day `D` spans **`9:00 PM (D-1)` through `8:00 PM (D)`** (`23h`, proportionally mapped across `plotWidth`):
    1. **`OVERNIGHT` (LEFT-most, `30.4%`)**: `9:00 PM (D-1)` → `3:55 AM` (Nasdaq) / `4:00 AM` (Arca). Fill `color.session.overnight.chartBg` (`#145E5CE6` D / `#0F4845C7` L), right dashed boundary (`0.75dp`, `2.5/2.5dp`), top label `OVERNIGHT`. Plots real Nasdaq last-sale points (`1.5dp` indigo polyline / `2.5dp` dots; never bridge gaps `> 5 min` or flat-fill to `now`).
    2. **`PRE` (`23.9%`)**: `4:00 AM` → `9:30 AM`. Fill `color.session.preMarket.chartBg`, right **`9:30` Regular Open marker** (`0.75dp` dashed `preMarket.chartDivider`), top label `PRE`.
    3. **`REGULAR` (`28.3%`)**: `9:30 AM` → `4:00 PM` (`1:00 PM` early close). Pure unshaded canvas (`#000000` D / `#FFFFFF` L), candles at `alpha = 1.0`, framed by **`9:30` Open** and **`4 PM` (`1 PM`) Close** markers.
    4. **`POST` (RIGHT-most, `17.4%`)**: `4:00 PM` → `8:00 PM` (`1:00–5:00 PM` early close). Fill `color.session.afterHours.chartBg`, left **`4 PM` Regular Close marker** (`0.75dp` dashed `afterHours.chartDivider`), top label `POST`. Extended candles render at `alpha = 0.88`.
- [ ] **Zero Floating Box Over Plot Center (Round 3b)**:
  - **REMOVE** any floating `"Nasdaq last sale"` or `"No overnight chart data yet"` card/box from the plot center.
  - Place source, `"through H:MM PM"` freshness, and empty-state text in the **`18dp` under-chart caption row** directly beneath the X-axis (**left**: source + freshness / status; **right**: `Overnight`, `Pre`, `Post` swatches).
  - When an `OVERNIGHT` band has `0` prints, render at most a subtle borderless corner hint (`9.5sp` Medium `color.text.tertiary`, `alpha = 0.80`: `"No chart prints yet"` active / `"No overnight prints"` completed) in the **bottom-left corner** of the `OVERNIGHT` band (`y = 179dp`), clear of the plot center and prior-close baseline.
- [ ] **Stale Overnight Feed Threshold & Label (`> 10 min` behind header quote)**:
  - When `headerOvernightQuoteTime - lastNasdaqChartPointTime > 10 min` (e.g. chart ends `9:02 PM` while header quote is `Sun 10:48 PM EST`):
    - **Header overnight quote stays current** (`138.07 -0.74 (-0.53%)` / `Mon Dec 7 trading day · Sun 10:48 PM EST`).
    - Chart trace terminates cleanly at `9:02 PM` with an endpoint dot while the `1.25dp` solid indigo `now` marker sits at `10:48 PM`.
    - Under-chart left caption displays `5dp` amber dot (`color.chart.staleDot`) + **`Nasdaq last sale · through 9:02 PM`** in `10.5sp` **SemiBold (`600`)** `color.chart.staleText` (`#FFB340` D / `#8A5A00` L).
  - When fresh (`<= 10 min` lag): render `Nasdaq last sale · through <h:mm a>` in `10.5sp` Medium (`500`) `color.text.secondary` (no amber dot).
- [ ] **Distinct Selected-Candle OHLC Strip vs. Key Statistics Session Label (Round 3b)**:
  - **OHLC Readout Strip above chart (`20dp`)**: Displays the **selected (or latest) individual candle's** O/H/L/C — never day-wide regular stats. Left = `O ... H ... L ... C ...` (or `O — H — L — C —` when 0 candles exist; `Last <price>` when scrubbing a single overnight sale point). Right = explicit label: `Candle · 7:45 PM` (latest candle), `Candle · Fri 7:45 PM` (holiday/weekend), `Candle · 2:15 PM` (scrubbing), `Sale · 9:02 PM ET` (scrubbing overnight point), or `No candles · 1D` (active overnight with 0 candles).
  - **Key Statistics Panel Session Header (`16dp` row directly below `stats-top-rule`, above Row 1)**: Left = `KEY STATISTICS` (`10.5sp` SemiBold uppercase `+0.4sp`, `color.text.tertiary`; `STATS` on `< 345dp`), Right = **`Regular session · <EEE MMM d>`** (`11.5sp` Medium `tnum`, `color.text.secondary`, e.g. `Regular session · Fri Dec 4` during Sun overnight/weekend, `Regular session · Mon Dec 7` during Mon regular/post/paused, `Regular session · Fri Jan 15` on MLK Day, `Session stats unavailable` on `SPCX`).
- [ ] **`8:00–9:00 PM` Daily Pause Boundary Decision**:
  - **NEVER place a `PAUSE` band inside a `1D` chart.**
  - During active `PAUSED` (`8:00–9:00 PM` Mon–Thu), display the completed trading day `D` (`9 PM D-1 → 8 PM D`) with an **`8dp` right-edge `45°` hatched termination strip** flush along the `8:00 PM` right border, and under-chart left caption `[hatch] 8–9 PM pause`.
- [ ] **X-Axis**:
  - Boundary-aligned ticks matching the resolved schedule: **`9 PM`**, **`4 AM`**, **`9:30`**, **`4 PM`**, **`8 PM`** (early close: `1 PM`, `5 PM`; compact `9p`/`4a`/`9:30`/`4p`/`8p` on `< 345dp`) + subtle **`ET`** unit label under the Y-axis gutter (`10sp` Medium, `color.text.tertiary`).

---

## 5. Watchlist & Home-Screen Widgets (Round 3b / 3c Explicit Regular vs. Overnight UI)

- [ ] **Official Regular Price, `%` Capsule & Sparkline Preserved**: Watchlist rows and all Widgets (`2×2` = 3 rows, `2×4` = 3 rows, `4×4` = 6 rows) keep the primary price, `%` capsule, and `1D` sparkline anchored to the **official regular session** (never contradicting the sparkline or overwriting regular OHLC).
- [ ] **`4×4` Widget Header Trade Date & Wall-Clock Weekday**: During active `OVERNIGHT`, `PRE_MARKET`, `REGULAR`, `AFTER_HOURS`, and `PAUSED`, display the **official trade date** (`Stocks  Dec 7` during Sun Dec 6 overnight — never `"Dec 6"`) alongside `[☾ Overnight]` (`[☾]` on `W3`) and **`Sun 10:48 PM ↻`** (always weekday-qualified `EEE h:mm a` in `Locale.US`). During `WEEKEND`/`HOLIDAY`, display the current local calendar date + `[Closed]` + `Sat 2:00 PM ↻` / `Mon 2:00 PM ↻`.
- [ ] **Watchlist Explicit Extended Sub-Row & 2-Line Header Strip**:
  - Header session strip (`38dp` during active extended sessions, hidden during normal `REGULAR`):
    - Line 1: **`[☾ Overnight] Mon Dec 7 trading day · Sun 10:48 PM EST`** (compact `< 360dp`: `[☾ Overnight] Mon Dec 7 day · Sun 10:48 PM`; paused: `[Paused] Tue Dec 8 trading day starts 9:00 PM tonight · Mon 8:30 PM EST`; holiday: `[Market closed] Holiday · Tue Jan 19 trading day starts 9:00 PM tonight · Mon 2:00 PM EST`).
    - Line 2: **`Capsules: Close · Fri Dec 4`** (unified regular-close label).
  - Active extended rows (`74dp` tall) add a labeled `16dp` bottom micro-row: Left = `☾ Overnight` / `☀ Pre-Market` / `◐ After Hours`, Right-aligned under capsule = **`138.07  -0.53%`** (honoring `invertGainLoss`). Rows without active extended quotes (`IBKR`, `SPCX`) stay `64–68dp` with no sub-row.
- [ ] **Widgets Per-Size Explicit Extended-Hours UI & Unified `Close · Fri Dec 4` Label**:
  - **`4×4` (`336×346dp`, 6 rows × `46.5dp`)**: Active extended rows replace Line 2 company name with **`☾ Overnight 138.07 -0.53%`** (`☾ Night` on `W3 < 290dp`; `☀ Pre` / `◐ Post` for pre/post); non-extended rows keep company name. Fixed `16dp` bottom footer reads **`Close · Fri Dec 4`** (left) · **`☾ Mon Dec 7 trading day`** (right; `W3`: `☾ Mon Dec 7 day`).
  - **`2×4` (`336×162dp`, 3 rows × `42.5dp`)**: Active extended rows replace Line 2 company name with **`☾ Overnight 668.42 -0.14%`** (`☾ Night` on `W3`). Fixed `17dp` bottom footer reads **`☾ Mon Dec 7 day · Close · Fri Dec 4`** (left; `W3`: `☾ Dec 7 day · Close · Fri Dec 4`; After Hours: `◐ Post · Close · Fri Dec 4`) · **`Sun 10:48 PM ↻`** (right).
  - **`2×2` (`168×162dp`, 3 rows × `42dp`)**: Active extended rows display inline `8.5dp` indigo `☾` next to ticker (`VOO ☾`, `QQQ ☾`) over truncated company name, paired with an always-visible tooltip-free `18dp` bottom caption bar: **`☾ Overnight`** (left; `☾ Night` for wide dates e.g. `Wed Sep 30`) · **`Close · Fri Dec 4`** (right). Ultra-narrow Fold cover **`W1 < 155dp`** documented shortest fallback: **`☾ Night`** (left) · **`Fri Dec 4`** (right — weekday+month+day preserved; `"Close · Fri 4"` and `"Close · Dec 4"` are **forbidden**). Scrollable refresh row uses **`Sun 10:48 PM ↻`**.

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

---

## 7. Round 3c — v0.1.3 Device Feedback Fixes (Unambiguous Trade Date vs. Wall Clock, `en-US` Locale, Unified Close Label)

Authoritative verification checklist closing the three v0.1.3 Galaxy Z Fold 8 device feedback items (full string matrix in [sessions.md](sessions.md) §4.3; widget sizing in [widgets.md](widgets.md) §3.4; locale token in [tokens.json](tokens.json) `meta.locale` & [tokens.md](tokens.md) §2.1):

- [ ] **1. Unambiguous Trade Date vs. Wall-Clock Time Everywhere**:
  - **FORBIDDEN**: `"☾ Overnight · Mon Dec 7 · 10:48 PM EST"` (reads like Monday 10:48 PM instead of Sunday 10:48 PM) or any bare `h:mm a` clock next to a trading day date without a weekday prefix.
  - **REQUIRED pattern**: Qualify the trade date with **`trading day`** (compact: **`day`**) and qualify every wall-clock timestamp with its **calendar weekday `EEE`**:
    - Watchlist header strip (full `>= 360dp`): `[☾ Overnight] Mon Dec 7 trading day · Sun 10:48 PM EST` (Line 1) + `Capsules: Close · Fri Dec 4` (Line 2). Compact (`< 360dp`): `[☾ Overnight] Mon Dec 7 day · Sun 10:48 PM`.
    - Stock Detail header: Line 3 `[☾ Overnight] 138.07 -0.74 (-0.53%)` (clean, no wrap); Line 4 `• Mon Dec 7 trading day · Sun 10:48 PM EST` (same pattern for Pre-Market `Mon Dec 7 trading day · Mon 7:12 AM EST`, After Hours `Fri Dec 4 trading day · Fri 7:59 PM EST`).
    - Paused / Holiday / Weekend: Include wall-clock weekday on Line 3 (`[Market closed] Mon 8:30 PM EST`, `[Market closed] MLK Day · Mon 2:00 PM EST`, `[Market closed] Weekend · Sat 2:00 PM EST`) and unambiguous reopen string on Line 4 (`Paused · Tue Dec 8 trading day starts 9:00 PM tonight`, `Holiday · Tue Jan 19 trading day starts 9:00 PM tonight`, `Mon Dec 7 trading day starts Sun 9:00 PM`).
    - Widgets: `4×4` header `Stocks Dec 7` + `[☾ Overnight] Sun 10:48 PM ↻` + footer `Close · Fri Dec 4` \| `☾ Mon Dec 7 trading day`; `2×4` footer `☾ Mon Dec 7 day · Close · Fri Dec 4` \| `Sun 10:48 PM ↻`; `2×2` scrollable refresh row `Sun 10:48 PM ↻`.
- [ ] **2. Mandatory `en-US` (`Locale.US`) Locale Everywhere (Hard Rule)**:
  - Every `DateTimeFormatter` / `SimpleDateFormat` call across the app and all widget providers (`2×2`, `2×4`, `4×4`) **MUST** pass **`Locale.US` (`en-US`)** explicitly — **never** `Locale.getDefault()` / system locale.
  - Verify on a device set to `zh-CN` (or any non-English system locale) that the large gray Stock List editorial date preserves exact `type.displayDate` typography (`34sp` SemiBold, `color.text.secondary`) and renders **`"December 6"`**, **never** `"十二月 6"`.
  - Verify widgets render English month/weekday/AM-PM tokens everywhere (`"Dec 7"`, `"Close · Fri Dec 4"`, `"Fri Dec 4"`, `"Sun 10:48 PM"`).
- [ ] **3. Unified Regular-Close Label (`Close · Fri Dec 4`) Across All Widget Sizes**:
  - Replace all legacy mismatched variants (`"Close: Fri Dec 4"`, `"Fri close"`, `"Close · Dec 4"`) with the single unified label **`Close · <EEE MMM d>`** (`Close · Fri Dec 4`) on **`4×4`**, **`2×4`**, and standard **`2×2` (`W2 >= 155dp`)**.
  - On ultra-narrow `2×2` Fold cover (`W1 < 155dp`), use the documented shortest fallback **`Fri Dec 4`** (retaining full weekday + month + day). **`"Close · Fri 4"` is forbidden**, and **`"Close · Dec 4"` is forbidden** unless the weekday is already present on the same line.
