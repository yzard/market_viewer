# US 23/5 Trading Sessions, Trade-Date Rules & Per-Ticker Schedules — `market_viewer`

Authoritative behavioral, visual, copy, chart-shading, watchlist/widget, time-formatting, and refresh-scheduling specification for **US 23/5 equities trading** (launched Sunday, December 6, 2026 at 9:00 PM ET), **per-ticker resolved trading schedules**, **trade-date assignment (`9:00 PM D-1 → 8:00 PM D`)**, and US market holidays/early-close days in `info.zhuoyin.marketviewer`.

All colors, alphas, typography, and hatch dimensions reference [tokens.md](tokens.md) and [tokens.json](tokens.json). Engineering's schedule model and regulatory sources live in `docs/market-schedule.md`.

Mockups (`@2x` PNGs in `mockups/png/`):
- Stock Detail Overnight — Sunday 9:17 PM EST (`Mon Dec 7 trading day`, Dark / Light): [detail-overnight-dark.html](mockups/detail-overnight-dark.html) · [detail-overnight-light.html](mockups/detail-overnight-light.html)
- Stock Detail Daily Pause — Monday 8:30 PM EST (Dark): [detail-paused-dark.html](mockups/detail-paused-dark.html)
- Stock Detail Holiday — MLK Day 2:00 PM EST (Light): [detail-holiday-light.html](mockups/detail-holiday-light.html)
- Watchlist Overnight (Dark): [list-overnight-dark.html](mockups/list-overnight-dark.html)
- Widget `4×4` Overnight (Dark): [widget-4x4-overnight-dark.html](mockups/widget-4x4-overnight-dark.html)

---

## 1. Schedule First, Then Draw — Per-Ticker Resolved Schedule

Before rendering any `1D` chart, session shading, open/close marker, or status chip, resolve the ticker's **trading schedule** from its listing exchange and venue rules. **Never hard-code `4:00 AM – 8:00 PM ET`.**

### 1.1 Schedule Resolution Hierarchy

| Priority | Exchange / Asset Class | Yahoo `exchange` Codes / Suffixes | Resolved Schedule | Detail Header Schedule Line |
|---|---|---|---|---|
| **1a** | **US NMS — Nasdaq-listed** | `NMS`, `NGM`, `NCM` *(e.g. `NVDA`, `QQQ`, `IBKR`, `AMD`, `AAPL`, `GOOG`, `AMZN`, `META`, `TSLA`)* | **US 23/5 · Nasdaq** (`America/New_York`): Overnight `9:00 PM (D-1) – 3:55 AM (D)`, Pre `4:00 – 9:30 AM`, Regular `9:30 AM – 4:00 PM` (`1:00 PM` early close), Post `4:00 – 8:00 PM` (`5:00 PM` early close). | `Schedule: US 23/5 · Nasdaq` |
| **1b** | **US NMS — NYSE / Arca / American / Cboe** | `NYQ`, `PCX`, `ASE`, `BTS`, `BATS`, `ARCX` *(e.g. `VOO` on `PCX`, NYSE-listed equities)* — **all US NMS stocks/ETFs are eligible overnight on NYSE Arca & Nasdaq 23/5** | **US 23/5 · NYSE Arca** (`America/New_York`): Overnight `9:00 PM (D-1) – 4:00 AM (D)`, Pre `4:00 – 9:30 AM`, Regular `9:30 AM – 4:00 PM` (`1:00 PM` early close), Post `4:00 – 8:00 PM` (`5:00 PM` early close). | `Schedule: US 23/5 · NYSE Arca` |
| **2** | **Non-US & Non-Equity Venues** | `.TO` (TSX), `.L` (LSE), `.HK` (HKEX), `*-USD` (Crypto), `=F` (CME Futures), etc. | Use that venue's own trading calendar, timezone, sessions, and holidays (e.g., TSX `9:30 AM – 4:00 PM ET` regular-only; Crypto `24/7` continuous with no extended/closed zones; CME Futures `6:00 PM – 5:00 PM ET` Sun–Fri). | `Schedule: TSX · 9:30 AM–4:00 PM ET` / `Schedule: Crypto · 24/7` / `Schedule: <Venue>` |
| **3** | **Fallback Only** | Unrecognized exchange codes | Derive session windows from Yahoo `meta.currentTradingPeriod.{pre,regular,post}` and `meta.exchangeTimezoneName`. | `Schedule: <exchangeName>` *(or omit if unlisted like `SPCX`)* |

### 1.2 Default Watchlist Resolved Schedules (Reference)

| Ticker | Listing Exchange (`Yahoo`) | Resolved Schedule | Overnight End (ET) | Detail Schedule Line |
|---|---|---|---|---|
| `VOO` | NYSE Arca (`PCX`) | US 23/5 · NYSE Arca | `4:00 AM` | `Schedule: US 23/5 · NYSE Arca` |
| `QQQ` | Nasdaq (`NGM`) | US 23/5 · Nasdaq | `3:55 AM` | `Schedule: US 23/5 · Nasdaq` |
| `IBKR` | Nasdaq (`NMS`) | US 23/5 · Nasdaq | `3:55 AM` | `Schedule: US 23/5 · Nasdaq` |
| `NVDA` | Nasdaq (`NMS`) | US 23/5 · Nasdaq | `3:55 AM` | `Schedule: US 23/5 · Nasdaq` |
| `SPCX` | Unlisted / Private | Unavailable | — | *(omitted — quote unavailable)* |
| `AMD`, `AAPL`, `GOOG`, `AMZN`, `META`, `TSLA` | Nasdaq (`NMS`) | US 23/5 · Nasdaq | `3:55 AM` | `Schedule: US 23/5 · Nasdaq` |

---

## 2. Official Trade-Date Rule & US 23/5 Calendar (`America/New_York`)

All US 23/5 session boundaries and trade dates are evaluated in **`America/New_York`** (tracking `EST` UTC-5 and `EDT` UTC-4 automatically).

### 2.1 Trade-Date Assignment Rule (Official Exchange Rules)

1. **9:00 PM – 11:59:59 PM ET on calendar day `D-1`** → carries the **NEXT calendar day `D`** as its **trade date** (e.g., Sunday Dec 6, 2026 `9:00 PM ET` is the open of **Monday Dec 7**'s trading day).
2. **12:00 AM (midnight) – 8:00 PM ET on calendar day `D`** → carries **same calendar day `D`** as its **trade date**.
3. **SIP vs. Exchange Boundary**: The SIP trade date runs `8:00 PM` prior day through `8:00 PM` current day; exchanges open overnight trading at `9:00 PM ET`, leaving `8:00 – 9:00 PM ET` (Mon–Thu) as the inter-day settlement/clearing pause **between** trading day `D` and trading day `D+1`.
4. **Consequence for `1D` Charts & Aggregations**:
   - **A `1D` chart for trading day `D` spans `9:00 PM` on `D-1` through `8:00 PM` on `D`** (23 continuous hours).
   - **Sunday `9:00 PM ET` is Monday's trade-date open** — the **LEFT-most** point (`x = 0`) of Monday's `1D` chart.
   - Daily candles, week ranges, and multi-session groupings key on **trade date `D`**, never raw calendar date.
   - **Official regular-session OHLC and official close remain strictly regular-session only (`9:30 AM – 4:00 PM ET`)**.

### 2.2 Standard US 23/5 Trading Day `D` (`9:00 PM D-1 → 8:00 PM D`)

| Order (L → R) | Session Enum | Window (ET) | Trade Date | Official OHLC? | Notes |
|---|---|---|---|---|---|
| **1 (Leftmost)** | `OVERNIGHT` | `9:00 PM (D-1) – 3:55 AM (D)` (Nasdaq) / `4:00 AM (D)` (NYSE Arca) | **`D`** | **No** | Opens the trading day. For Nasdaq schedules, handle the `3:55 – 4:00 AM` 5-minute venue handoff smoothly under `OVERNIGHT` (no jarring `"Paused"` flash). |
| **2** | `PRE_MARKET` | `4:00 AM – 9:30 AM (D)` | **`D`** | **No** | Standard US pre-market. Right boundary (`9:30 AM`) is the **Regular Open** marker. |
| **3** | `REGULAR` | `9:30 AM – 4:00 PM (D)` *(Early close: `9:30 AM – 1:00 PM`)* | **`D`** | **Yes** | **Single source of truth** for official Open, High, Low, Close, Volume, and primary daily change. Bounded by **Open (`9:30`)** and **Close (`4:00` / `1:00`)** markers. |
| **4 (Rightmost)** | `AFTER_HOURS` | `4:00 PM – 8:00 PM (D)` *(Early close: `1:00 PM – 5:00 PM`)* | **`D`** | **No** | Closes trading day `D` at `8:00 PM` (`5:00 PM` on early-close days). |
| *Between Days* | `PAUSED` | `8:00 PM – 9:00 PM` Mon–Thu *(Early close: `5:00 PM – 9:00 PM`)* | *Boundary `D → D+1`* | **No** | **Outside** any single `1D` chart; daily settlement pause separating trade date `D` from `D+1`. |
| *Weekend* | `WEEKEND_CLOSED` | Fri `8:00 PM` → Sun `9:00 PM` *(or Mon `9:00 PM` on Mon holidays)* | *Closed* | **No** | Continuous 49-hour (or 73-hour holiday weekend) close. |

### 2.3 US Market Holidays & Early-Close Days (Official NYSE / Nasdaq Calendar)

Holidays and early closes are sourced from the official NYSE / Nasdaq annual holiday schedule (`New Year's Day`, `Martin Luther King Jr. Day`, `Presidents' Day`, `Good Friday`, `Memorial Day`, `Juneteenth`, `Independence Day`, `Labor Day`, `Thanksgiving Day`, `Christmas Day`) — never guessed.

| Calendar Pattern | Closed Window (ET) | Next Trade Date Open (ET) | Detail Header Sub-Line String |
|---|---|---|---|
| **Monday Holiday** *(MLK Day, Presidents' Day, Memorial Day, Labor Day)* | Fri `8:00 PM` → Mon `9:00 PM` (no Sunday 9:00 PM overnight) | **Mon `9:00 PM`** (opens **Tuesday** trade date) | On Mon daytime: **`Holiday · resumes 9:00 PM`** *(Sat/Sun prior: `Holiday weekend · resumes Mon 9:00 PM`)* |
| **Tue–Thu Holiday** *(Thanksgiving Thu, Juneteenth, mid-week July 4 / Christmas / New Year's)* | Prior day `8:00 PM` → Holiday `9:00 PM` (no overnight into holiday daytime) | **Holiday `9:00 PM`** (opens **next weekday** trade date) | On holiday daytime: **`Holiday · resumes 9:00 PM`** |
| **Friday Holiday** *(Good Friday, Fri-observed July 4 / Christmas / New Year's)* | Thu `8:00 PM` → Sun `9:00 PM` (follows weekend pattern) | **Sun `9:00 PM`** (opens **Monday** trade date) | On Fri daytime: **`Holiday · resumes Sun 9:00 PM`** *(Sat/Sun: `Resumes Sun 9:00 PM`)* |
| **Early-Close Day** *(July 3, Day after Thanksgiving, Dec 24)* | Regular closes **`1:00 PM`**; Post `1:00 – 5:00 PM`; Pause `5:00 – 9:00 PM` (Mon–Thu) or weekend (Fri) | `9:00 PM` (Mon–Thu) or `Sun 9:00 PM` (Fri) | Inline amber chip **`Early close 1:00 PM`** during Pre-Market & Regular |

### 2.4 Authoritative Regulatory & Exchange Sources
- NYSE Extended Hours Trading FAQ: `https://www.nyse.com/publicdocs/nyse/NYSE_Extended_Hours_Trading_FAQ.pdf`
- NYSE Arca Equities Rule Interpretation RM-26-08 (11.10.2026): `https://www.nyse.com/publicdocs/nyse/markets/nyse-arca/rule-interpretations/2026/Extended_Hours_Trading_(Arca_Equities)_(11.10.2026).pdf`
- Nasdaq Global Trading Hours FAQs: `https://www.nasdaq.com/docs/nasdaq-global-trading-hours-faqs`
- Nasdaq Stock Market Holiday Schedule: `https://www.nasdaq.com/market-activity/stock-market-holiday-schedule`

---

## 3. Official OHLC Invariant & Honest Handling of Missing Overnight Chart Bars

1. **Official Regular-Session Price & OHLC Only**:
   - The Stock Detail hero price (`36sp` Bold), primary regular delta (`At close · <EEE MMM d>` / `Today`), Key Statistics (`Open`, `Prev Close`, `Day High`, `Day Low`, `Volume`), Watchlist primary price & `%` capsule, and Widget primary price & `%` capsule **always** come from the official regular session (`regularMarketPrice`, `chartPreviousClose`).
   - Extended (`Overnight`, `Pre-Market`, `After Hours`) prints are displayed **separately** and never overwrite official regular OHLC or regular `%` change.
   - Extended delta formula: `extendedChange = extendedPrice - officialRegularClose`, `extendedChangePercent = (extendedChange / officialRegularClose) * 100`.
     - Example (`NVDA`, Sun Dec 6, 2026 `9:17 PM EST`, **Mon Dec 7 trading day**): Official Fri Dec 4 close `138.81` (`-11.76`, `-7.81%` vs prev close `150.57`); Overnight quote `138.07` → Overnight delta **`-0.74 (-0.53%)`**.
2. **Honest Handling of Missing Overnight Chart Bars**:
   - Yahoo Finance `/v8/finance/chart` currently returns `pre`, `regular`, and `post` intraday OHLCV bars and **returns NO overnight (`9:00 PM – 4:00 AM`) candles**.
   - An overnight **quote** (`price`, `change`, `changePercent`, `timestamp`) is available from the secondary quote endpoint.
   - **Strict UI Rule**: **Never invent, interpolate, or synthesize overnight candles or flat bars.**
     - **During `OVERNIGHT` (e.g. Sun `9:17 PM EST` → `Mon Dec 7 trading day`) when 0 overnight candles exist**: The `1D` chart shows trading day `D`'s (`Mon Dec 7`) full 23-hour schedule frame (`9 PM → 4 AM → 9:30 → 4 PM → 8 PM`), highlights only the elapsed overnight segment so far (`9:00 PM → current time` inside the left-most `OVERNIGHT` band), displays the truthful prior official close (`138.81`) dotted horizontal reference line, leaves `O/H/L/C` readout as `—`, leaves upcoming `PRE`/`REGULAR`/`POST` zones empty, and shows the centered quiet caption **`"No overnight chart data yet"`** (with subtle sub-caption `"Live quote 138.07 · Regular opens 9:30 AM ET"`). **Do NOT plot Friday's candles inside Monday's `1D` chart.**
     - **During `PRE`, `REGULAR`, `POST`, `PAUSED`, or completed session (`Holiday`/`Weekend`) when `PRE`/`REGULAR`/`POST` candles exist but overnight bars were absent**: Keep the left-most `OVERNIGHT` zone shaded on the `9 PM → 8 PM` timeline with quiet centered **`"No overnight\nchart data"`** inside that band, and plot all real `PRE`, `REGULAR`, and `POST` candles in their exact scheduled zones.
     - **When a provider DOES return overnight bars**: Plot them left-to-right starting at `9:00 PM` (`x = 0`, Monday's first bar on Sunday 9 PM!) at `alpha = 0.88` inside the `OVERNIGHT` zone, and automatically hide the empty-data caption.

---

## 4. Master Session States Table (Exact Strings, Trade-Date Labels & Tokens)

Every state below specifies exact copy, chip token group (`color.session.*` from [tokens.json](tokens.json)), vector glyph, and display surfaces. Gain/loss deltas always honor global `invertGainLoss` (colors swap; `+`/`-` signs never flip).

| State | Regular Change Context Label (Detail) | Secondary Line Chip Label | Chip Token Group | Chip Glyph (`10dp` / `11dp`) | Exact Secondary Line Content (Stock Detail) | Detail Trade-Date Meta Line | Watchlist Header Strip | `4×4` Widget Header Tag |
|---|---|---|---|---|---|---|---|---|
| **`REGULAR`** *(normal day)* | `Today` | *(none)* | — | *(none)* | *(omitted — clean 2-line lockup)* | *(omitted — calendar date = trade date)* | *(hidden)* | *(hidden)* |
| **`REGULAR`** *(early-close day)* | `Today` | `Early close 1:00 PM` | `session.earlyClose` | `clock` (`10dp`) | `[Early close 1:00 PM]` `US markets close at 1:00 PM EST` | *(omitted)* | `[Early close 1:00 PM]` | `1:00 PM` *(amber micro tag)* |
| **`OVERNIGHT`** *(quote available)* | `At close · <EEE MMM d>` *(e.g. `At close · Fri Dec 4`)* | `Overnight` | `session.overnight` | `moon` (`10dp` / `11dp`) | `[☾ Overnight]` `138.07` `-0.74 (-0.53%)` `· 9:17 PM EST` | **`Mon Dec 7 trading day`** *(always shown during overnight so pre-midnight rollover is unmistakable)* | `[☾ Overnight]` `9:17 PM EST · At close prices` | `[☾ Overnight]` *(icon-only `☾` on `W3`)* |
| **`OVERNIGHT`** *(no overnight quote)* | `At close · <EEE MMM d>` | `Overnight` | `session.overnight` | `moon` (`10dp`) | `[☾ Overnight]` `No overnight trades yet · 9:17 PM EST` | **`Mon Dec 7 trading day`** | Same as above *(row omits moon glyph)* | Same as above *(row omits moon glyph)* |
| **`PRE_MARKET`** | `At close · <EEE MMM d>` | `Pre-Market` | `session.preMarket` | `sunrise` (`10dp` / `11dp`) | `[☀ Pre-Market]` `139.40` `+0.59 (+0.43%)` `· 7:12 AM EST` *(add `[Early close 1:00 PM]` on early-close days)* | *(optional `<EEE MMM d> trading day`)* | `[☀ Pre-Market]` `7:12 AM EST · At close prices` | `[☀ Pre-Market]` *(icon-only `☀` on `W3`)* |
| **`AFTER_HOURS`** | `At close · <EEE MMM d>` | `After Hours` | `session.afterHours` | `twilight` (`10dp` / `11dp`) | `[◐ After Hours]` `139.12` `+0.31 (+0.22%)` `· 5:48 PM EST` | *(omitted — same calendar day)* | `[◐ After Hours]` `5:48 PM EST · At close prices` | `[◐ After Hours]` *(icon-only `◐` on `W3`)* |
| **`PAUSED`** *(Mon–Thu 8–9 PM ET)* | `At close · <EEE MMM d>` | `Market closed` | `session.closed` *(edge hatch uses `session.paused`)* | *(none)* | `[Market closed]` **`Paused · resumes 9:00 PM`** `· 8:30 PM EST` | **`Mon Dec 7 completed · Tue Dec 8 opens 9:00 PM ET`** | `[Paused]` `Resumes 9:00 PM EST` *(NOT "Market closed"!)* | `Paused` *(amber micro tag)* |
| **`HOLIDAY_DAYTIME`** *(Mon–Thu holiday)* | `At close · <EEE MMM d>` | `Market closed` | `session.closed` | *(none)* | `[Market closed]` **`Holiday · resumes 9:00 PM`** `· 2:00 PM EST` | **`MLK Day · Tue Jan 19 opens 9:00 PM ET`** | `[Market closed]` `Holiday · resumes 9:00 PM` | `Closed` *(neutral micro tag)* |
| **`HOLIDAY_FRIDAY`** *(Fri holiday)* | `At close · <EEE MMM d>` | `Market closed` | `session.closed` | *(none)* | `[Market closed]` **`Holiday · resumes Sun 9:00 PM`** | **`Good Friday · Mon Apr 5 opens Sun 9:00 PM ET`** | `[Market closed]` `Holiday · resumes Sun 9:00 PM` | `Closed` |
| **`WEEKEND_CLOSED`** *(Fri 8 PM–Sun 9 PM)* | `At close · <EEE MMM d>` | `Market closed` | `session.closed` | *(none)* | `[Market closed]` **`Resumes Sun 9:00 PM`** *(or `Holiday weekend · resumes Mon 9:00 PM` before Mon holiday)* | **`Weekend · Mon Dec 7 opens Sun 9:00 PM ET`** | `[Market closed]` `Resumes Sun 9:00 PM` | `Closed` |

### 4.1 Stock Detail Header Additions (Schedule Line & Trade-Date Label)
- **Schedule Line (in Ticker Identity Block, directly beneath Company Name, `marginTop = 3dp`)**:
  - Format: **`Schedule: US 23/5 · Nasdaq`** or **`Schedule: US 23/5 · NYSE Arca`** (or non-US venue e.g. `Schedule: TSX · 9:30 AM–4:00 PM ET`, `Schedule: Crypto · 24/7`).
  - Style: `11.5sp` Medium (`500`), `LH 15sp`, `color.text.tertiary` (`#636366` D / `#8E8E93` L), single line with `TextOverflow.Ellipsis`. Omitted on unavailable tickers (`SPCX`).
- **Trade-Date Label (in Price/Session Header Block, `marginTop = 5dp` beneath the Extended/Status line)**:
  - Always shown during **`OVERNIGHT`** so the pre-midnight trade-date rollover (`Sun Dec 6 9:17 PM EST` → **`Mon Dec 7 trading day`**) is unmistakable.
  - Visual treatment: `5dp` circular indicator dot (`color.session.overnight.glyph` during overnight; `color.text.tertiary` during paused/holiday/weekend) + `6dp` gap + **`Mon Dec 7 trading day`** (`12sp` Medium `500`, `LH 16sp`, `color.text.secondary`).
- **Session Chip Geometry & Glyphs**:
  - Height: `20dp` (`size.sessionChipHeight`), radius: `6dp` (`radius.capsule`), horizontal padding: `7dp`, border: `0.5dp` (`color.session.<key>.chipBorder`), fill: `color.session.<key>.chipBg`.
  - Label: `type.sessionChip` (`11sp` SemiBold, `LH 14sp`, `color.session.<key>.chipText`).
  - Optional leading glyph (`10dp × 10dp`, `marginEnd = 4dp`, tint `color.session.<key>.glyph`): crescent `moon` (Overnight), `sunrise` (Pre-Market), `twilight` split-circle (After Hours), `clock` (Early Close).
  - Wrap cleanly via Compose `FlowRow(horizontalArrangement = spacedBy(6.dp), verticalArrangement = spacedBy(4.dp))` on narrow `< 345dp` Fold cover screens or `fontScale >= 1.2×`.

---

## 5. `1D` Candlestick Chart Layout, Session Shading, Pause Boundary Decision & Axis Spec

Applies to **`1D` range only** (`1W`, `1M`, `3M`, `1Y`, `5Y` show clean unshaded multi-day candles).

### 5.1 Left-to-Right `1D` Schedule Geometry (Trading Day `D`: `9:00 PM D-1 → 8:00 PM D`)

Every `1D` chart maps the **ticker's resolved trading day `D`** linearly across `plotWidth` (`313dp` on a `393dp` phone). For US 23/5 securities (`1380` minutes = `23h`), the four zones appear strictly left-to-right from `9:00 PM (D-1)` to `8:00 PM (D)`:

All zone fills span from `y = 0` (top of candlestick pane) down to `y = 224dp` (bottom of volume sub-pane), behind gridlines and candlesticks.

| Order (L → R) | Zone | Scheduled Window (ET) | Width Ratio (US 23/5) | Background Fill | Boundary Dividers & Markers | Top Micro-Label (`y = 12dp`) | Candles & Empty-State Treatment |
|---|---|---|---|---|---|---|---|
| **1 (Left)** | **`OVERNIGHT`** | `9:00 PM (D-1) – 3:55 AM (D)` (Nasdaq) / `4:00 AM (D)` (Arca) | **`30.4%`** (`7h / 23h`, `~95dp` on `313dp`) | `color.session.overnight.chartBg` (Dark `#145E5CE6` / Light `#0F4845C7`) | Right boundary (`4:00 AM`, with subtle `3:55 AM` Nasdaq handoff tolerance): `0.75dp` dashed (`2.5/2.5dp`) `color.session.overnight.chartDivider` | `OVERNIGHT` (`9.5sp` SemiBold, `session.overnight.chipText`, `alpha = 0.90`; `NIGHT` if `< 58dp`) | If overnight bars exist: plot starting at `9:00 PM` (`x = 0`) at `alpha = 0.88`. If 0 overnight bars exist during active `OVERNIGHT`: highlight elapsed sliver (`9:00 PM → now`) with a `1.25dp` solid vertical now-line + top dot, and show centered **`"No overnight chart data yet"`** across the plot canvas. If viewing later in day `D` with 0 overnight bars: show quiet two-line **`"No overnight\nchart data"`** centered inside this band. |
| **2** | **`PRE`** | `4:00 AM – 9:30 AM (D)` | **`23.9%`** (`5.5h / 23h`, `~75dp`) | `color.session.preMarket.chartBg` (Dark `#1232ADE6` / Light `#0D0071A4`); soften to `0.65` relative alpha when future/unstarted | Right boundary (**`9:30 AM` Regular Open marker**): `0.75dp` dashed `color.session.preMarket.chartDivider` + subtle `4dp` open tick at top/bottom | `PRE` (`9.5sp` SemiBold, `session.preMarket.chipText`, `alpha = 0.85`; `0.60` if future) | Real Yahoo pre-market bars at `alpha = 0.88`. Empty when future (during Sunday/night overnight). |
| **3** | **`REGULAR`** | `9:30 AM – 4:00 PM (D)` *(Early close: `9:30 AM – 1:00 PM`)* | **`28.3%`** (`6.5h / 23h`, `~88.5dp`; early close `17.5%` of `20h` day) | Pure canvas (`#000000` D / `#FFFFFF` L) — **unshaded** | Framed by **`9:30` Open** (left) and **`4 PM` / `1 PM` Close** (right) `0.75dp` dashed vertical markers | *(none when candles present; quiet `REGULAR` `8.5sp` `color.text.tertiary` only when empty/future)* | Full-opacity (`1.0`) official regular-session candlesticks + volume. Empty when future. |
| **4 (Right)** | **`POST`** | `4:00 PM – 8:00 PM (D)` *(Early close: `1:00 – 5:00 PM`)* | **`17.4%`** (`4h / 23h`, `~54.5dp`) | `color.session.afterHours.chartBg` (Dark `#14A277FF` / Light `#0F6001D2`); soften to `0.65` relative alpha when future | Left boundary (**`4:00 PM` Regular Close marker**): `0.75dp` dashed `color.session.afterHours.chartDivider`; right edge (`8:00 PM`) closes trading day `D` | `POST` (`9.5sp` SemiBold, `session.afterHours.chipText`, `alpha = 0.85`; `0.60` if future) | Real Yahoo post-market bars at `alpha = 0.88`. Empty when future. |

> **Non-US / Non-23/5 Venues**: When a ticker resolves to a non-23/5 schedule (e.g., TSX `9:30 AM – 4:00 PM ET` regular-only, or Crypto `24/7`), draw **only** the sessions defined by that venue's resolved schedule (e.g., full-width unshaded regular plot with `9:30`..`4 PM` ticks for TSX; unshaded rolling 24h ticks for Crypto).

### 5.2 Design Decision: `8:00 – 9:00 PM ET` Daily Pause Is a Trade-Date Boundary (Edge Treatment Only)

**Decision**: The `8:00 – 9:00 PM ET` daily settlement pause is **NEVER drawn as an interior band inside a `1D` chart**.

- **Rationale**: Under official NYSE Arca & Nasdaq rules, trading day `D` runs `9:00 PM (D-1) → 8:00 PM (D)` and trading day `D+1` begins at `9:00 PM (D)`. Placing an `8–9 PM` pause band inside a single `1D` chart would conflate two separate trade dates (`D` and `D+1`) on one `1D` axis.
- **Active `PAUSED` Window (`8:00 – 9:00 PM ET` Mon–Thu, or `5:00 – 9:00 PM ET` early-close Mon–Thu)**:
  - The `1D` chart keeps displaying the just-completed trading day `D` (`9 PM D-1 → 8 PM D`) in full.
  - Render an **`8dp` right-edge hatched termination strip** (`color.session.paused.hatchBg` + `45°` `1.0dp` hatch at `6.0dp` spacing, `color.session.paused.hatchStroke`, bounded on the left by `8:00 PM` `0.75dp` dashed line `color.session.paused.chartDivider`) flush along the right edge (`x = 305..313dp` or immediately abutting `8:00 PM`), signaling visually that trade date `D` has closed and the market is sitting in the `8–9 PM` inter-day boundary.
  - Pair with the Detail header status (`[Market closed] Paused · resumes 9:00 PM · 8:30 PM EST`), trade-date line (`Mon Dec 7 completed · Tue Dec 8 opens 9:00 PM ET`), and legend right-hand note (`8–9 PM pause`).
- **Active `OVERNIGHT` (`9:00 PM D-1 → 4:00 AM D`) & All Other Sessions**:
  - No pause strip is shown on the `1D` chart (and no `Pause` swatch appears in the legend). At `9:00 PM`, the chart cleanly rolls over to trading day `D` starting at `x = 0` (`9 PM`).

### 5.3 Holiday & Weekend `1D` Chart Treatment
- When the market is closed for a **Holiday** (e.g., MLK Day Mon Jan 18, 2027 `2:00 PM EST`) or **Weekend** and Yahoo returns the most recent completed trading day (`Fri Jan 15`), render Friday's full `9 PM (Thu) → 8 PM (Fri)` `1D` layout (`OVERNIGHT` leftmost empty/data + `PRE` + `REGULAR` + `POST`) with **no** pause edge strip.
- Update the OHLC strip right-hand context label to **`"Last session · Fri Jan 15"`** (`11sp` Medium, `color.text.secondary`).
- If Yahoo returns `0` candles on a holiday/weekend, render the empty-plot panel: `"Market closed"` + `"No intraday candles yet. Resumes 9:00 PM EST."` + `[View 1W]` pill.

### 5.4 X-Axis Labels & Compact Session Legend
- **X-Axis Ticks (`height = 20dp`, `type.chartAxis`, `11sp` Medium `tnum`, `color.chart.axisText`)**:
  - Align ticks directly to the resolved schedule's session boundaries:
    - **US 23/5 standard day (`9 PM D-1 → 8 PM D`)**: **`9 PM`** (`x = 0`, start), **`4 AM`** (`30.4%`, middle), **`9:30`** (`54.3%`, middle — Regular Open), **`4 PM`** (`82.6%`, middle — Regular Close), **`8 PM`** (`100%`, end).
    - **US 23/5 early-close day (`9 PM D-1 → 5 PM D`, 20h)**: **`9 PM`**, **`4 AM`**, **`9:30`**, **`1 PM`**, **`5 PM`**.
    - **Narrow Fold Cover (`< 345dp` width)**: Compact to `9p`, `4a`, `9:30`, `4p`, `8p` if label width would otherwise come within `< 8dp` of a neighbor.
  - Append a subtle **`ET`** unit label right-aligned under the Y-axis gutter (`x = 361dp`, `y = 239dp`, `10sp` Medium, `color.text.tertiary`) — or the resolved venue timezone (`GMT`, `UTC`, etc.) for non-US tickers.
- **Compact Session Legend Strip (`height = 18dp`, `marginTop = 4dp` directly beneath X-axis, `1D` only)**:
  - Shown **only** when one or more extended/overnight zones are present in the resolved `1D` schedule.
  - Left-aligned horizontal `Row` (`gap = 12dp`, `align = CenterVertically`), ordered strictly left-to-right matching the `1D` timeline:
    - `8×8dp` rounded square (`r = 2dp`, `0.5dp` border `chartDivider`, fill `chipBg`) + `4dp` gap + `10.5sp` Medium `color.text.secondary`:
      - **`Overnight`** (`session.overnight`)
      - **`Pre`** (`session.preMarket`)
      - **`Post`** (`session.afterHours`)
  - Optional right-aligned contextual note (`10.5sp` Medium, `color.text.tertiary`): e.g. `Sun 9 PM – Mon 8 PM` during active Sunday overnight, `8–9 PM pause` during active daily pause, or `MLK Day · US markets closed` on a holiday.

---

## 6. Watchlist Row & Widget Behavior (Decision & Justification)

### 6.1 Design Decision: Regular Close Primary + Compact Session Indicators

| Surface | Primary Price & `%` Capsule | Sparkline | Extended / Overnight Price | Session Indicator | `"Market closed"` Indicator |
|---|---|---|---|---|---|
| **Stock List (Watchlist)** | **Official regular close** (`138.81`, `-7.81%`) | Official regular `1D` sparkline | **Detail screen only** (row stays `68dp` compact) | Header session strip (`[☾ Overnight] 9:17 PM EST · At close prices`) + `11dp` vector glyph beside ticker (`NVDA ☾`) **only on rows with an active extended quote** | **Weekend & Holiday only** (never during Overnight, Pre-Market, After Hours, or Regular; Daily Pause shows `[Paused] Resumes 9:00 PM EST`) |
| **Widgets (`4×4`, `2×4`, `2×2`)** | **Official regular close** (`138.81`, `-7.81%`) | Official regular `1D` sparkline | **Detail screen only** (preserves exact `3 / 3 / 6` visible rows) | `4×4` header pill `[☾ Overnight]` (`W4`) or `[☾]` (`W3`) left of `9:17 PM ↻`; `9.5dp` glyph beside ticker on `W3/W4` rows with active extended quote (omitted on `2×2 W1/W2` narrow rows) | **Weekend & Holiday only** (`Closed` micro tag in `4×4` header; `Closed · 9:17 PM` in `2×2`/`2×4` scrollable footer) |
| **Stock Detail** | **Official regular close** (`138.81` + `-11.76 (-7.81%) At close · Fri Dec 4`) | Full `1D` K-line (`9 PM D-1 → 8 PM D`) from resolved schedule | **Dedicated secondary line** (`[☾ Overnight] 138.07 -0.74 (-0.53%) · 9:17 PM EST`) + trade-date label (`Mon Dec 7 trading day`) + schedule line (`Schedule: US 23/5 · Nasdaq`) | Full session chip + timestamp + trade-date label | Shown in Detail header during Weekend, Holiday, and Daily Pause (`[Market closed]` + exact reason/resume time) |

### 6.2 Justification (Why Watchlist & Widgets Stay Anchored to Official Regular Close)

1. **Zero Sparkline/Capsule Contradiction**: Because Yahoo's chart endpoint has no overnight bars, replacing the row's price and `%` capsule with an overnight quote (`138.07`, `-0.53%`) while the adjacent sparkline plots the official regular session (`-7.81%` steep drop) would contradict visually. Locking price, capsule, and sparkline to the official regular session keeps every row visually truthful.
2. **Official OHLC Invariant**: Preserves the rule that official regular-session OHLC and official close stay regular-only.
3. **True iOS Stocks Ergonomics & Density**: Preserves `68dp` Watchlist rows, exact `3 / 3 / 6` visible widget rows (`round2-conformance.md` §1.1), and Samsung Galaxy Z Fold cover screen legibility (`132–345dp`).
4. **Honest Overnight Discoverability**: The compact header session strip + per-row `11dp` indigo moon / cyan sun / violet twilight glyph signals live off-hours activity without cluttering the row.

---

## 7. Time Formatting & Timezone Rules

All US market-clock timestamps format in **US Eastern Time (`America/New_York`)** with **tabular numerals (`tnum`)**, never 24-hour military strings in prose headers:

| Context | Format Pattern | Examples |
|---|---|---|
| **Extended quote timestamp (Detail & List strip)** | `h:mm a z` (12-hour, no leading zero, uppercase `AM`/`PM`, 3-letter `EST` or `EDT`) | `9:17 PM EST`, `7:12 AM EDT`, `5:48 PM EST` |
| **Official close date context (Detail)** | `At close · EEE MMM d` | `At close · Fri Dec 4`, `At close · Mon Dec 7` |
| **Trade-date header label (Detail, during Overnight)** | `EEE MMM d trading day` | `Mon Dec 7 trading day`, `Tue Jan 19 trading day` |
| **Schedule line (Detail)** | `Schedule: <Calendar> · <Venue>` | `Schedule: US 23/5 · Nasdaq`, `Schedule: US 23/5 · NYSE Arca` |
| **Same-day resume time (Pause / Mon–Thu Holiday)** | `resumes h:mm a` (ET implied) | `Paused · resumes 9:00 PM`, `Holiday · resumes 9:00 PM` |
| **Multi-day resume time (Weekend / Fri Holiday)** | `resumes EEE h:mm a` | `Resumes Sun 9:00 PM`, `Holiday · resumes Sun 9:00 PM`, `Holiday weekend · resumes Mon 9:00 PM` |
| **Early-close notice** | `Early close h:mm a` | `Early close 1:00 PM` |
| **Widget header clock (`4×4`)** | `h:mm a` | `9:17 PM` |
| **`1D` Chart X-Axis ticks (US 23/5)** | `9 PM`, `4 AM`, `9:30`, `4 PM`, `8 PM` *(early close: `1 PM`, `5 PM`; compact `9p`/`4a`/`9:30`/`4p`/`8p` on `< 345dp`)* + `ET` under Y-axis | `9 PM`, `4 AM`, `9:30`, `4 PM`, `8 PM` |
| **OHLC strip right label** | Active overnight: `EEE MMM d · 1D` · Intraday: `1D · 15m` · Holiday/Weekend: `Last session · EEE MMM d` | `Mon Dec 7 · 1D`, `Last session · Fri Jan 15` |

---

## 8. Refresh Scheduling Guidance (23/5 Open vs. Closed Windows)

When the user selects **`1 minute`** or **`5 minutes`** in Settings, the scheduler evaluates the resolved trading schedule (for US NMS tickers, US 23/5 in `America/New_York`):

| Session State | Counts as "Open"? | Foreground App (`1m` / `5m`) | Background Widgets (`1m` / `5m` Alarm / Chained Work) | Chart vs. Quote Polling Optimization |
|---|---|---|---|---|
| **`OVERNIGHT`** (`9:00 PM D-1 – 3:55/4:00 AM D`, Sun–Thu) | **Yes (Overnight Open)** | Exact user interval (`1m` / `5m`) on **overnight quote endpoint** | Coalesce `1m` → `5m` (keep `5m` at `5m`) during overnight background widget alarms; resume full `1m` at `4:00 AM` Pre-Market | **Quote-only polling** when `/v8/finance/chart` reports no overnight bars for trade date `D` (re-check chart on manual pull-to-refresh or at `4:00 AM` Pre-Market open) |
| **`PRE_MARKET`** (`4:00 – 9:30 AM`) | **Yes (Extended Open)** | Exact user interval (`1m` / `5m`) | Exact user interval (`1m` / `5m`) | Poll both quotes + `1D` pre-market bars |
| **`REGULAR`** (`9:30 AM – 4:00 PM` / `1:00 PM` early) | **Yes (Primary Open)** | Exact user interval (`1m` / `5m`) | Exact user interval (`1m` / `5m`, subject to OS Doze) | Poll both quotes + active `1D` chart/sparklines |
| **`AFTER_HOURS`** (`4:00 – 8:00 PM` / `1:00–5:00 PM` early) | **Yes (Extended Open)** | Exact user interval (`1m` / `5m`) | Exact user interval (`1m` / `5m`) | Poll both quotes + `1D` post-market bars |
| **`PAUSED`** (`8:00 – 9:00 PM` Mon–Thu; inter-day boundary) | **No (Settlement Pause)** | 1 final settlement fetch at `8:02 PM ET`, then sleep until `9:00 PM ET` trade-date rollover | 1 final settlement sync at `8:02 PM ET`, then schedule next wake for `9:00 PM ET` | Captures final post-market print cleanly, then rolls over to `D+1` at `9:00 PM ET` |
| **`HOLIDAY_DAYTIME` / `HOLIDAY_FRIDAY`** | **No (Closed)** | Suspend `1m`/`5m` polling | Suspend background alarms; wake at `9:00 PM ET` (Mon–Thu holiday) or `Sun 9:00 PM ET` (Fri holiday) | Zero wasted network/battery on closed market days |
| **`WEEKEND_CLOSED`** (Fri `8:00 PM` – Sun `9:00 PM`) | **No (Closed)** | Suspend `1m`/`5m` polling after 1 final sync at Fri `8:02 PM ET` | Suspend background alarms; wake at `Sun 9:00 PM ET` (or `Mon 9:00 PM ET` if Monday is a US holiday) | Zero weekend wakeups |

> **Manual Override Rule**: Pull-to-refresh on Stock List / Stock Detail, `••• → Refresh Now`, and tapping the widget refresh icon (`↻`) **always execute immediately** in every session state, including `PAUSED`, `HOLIDAY`, and `WEEKEND_CLOSED`.
>
> **Settings Footer Update**: Inform users transparently that `1 minute` and `5 minutes` rapid refreshes run automatically during active US 23/5 trading hours (Overnight, Pre-Market, Regular, and After Hours) and automatically pause during the `8–9 PM ET` inter-day pause, weekends, and US holidays to save battery.
