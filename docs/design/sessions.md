# US 23/5 Trading Sessions, Trade-Date Rules & Per-Ticker Schedules — `market_viewer`

Authoritative behavioral, visual, copy, chart-shading, watchlist/widget, time-formatting, and refresh-scheduling specification for **US 23/5 equities trading** (launched Sunday, December 6, 2026 at 9:00 PM ET), **per-ticker resolved trading schedules**, **trade-date assignment (`9:00 PM D-1 → 8:00 PM D`)**, and US market holidays/early-close days in `info.zhuoyin.marketviewer`.

All colors, alphas, typography, and hatch dimensions reference [tokens.md](tokens.md) and [tokens.json](tokens.json). Engineering's schedule model and regulatory sources live in `docs/market-schedule.md`.

Mockups (`@2x` PNGs in `mockups/png/`):
- Stock Detail Overnight — Sunday `10:48 PM EST` (`Mon Dec 7 trading day · Sun 10:48 PM EST`, stale Nasdaq line through `9:02 PM`, Dark / Light): [detail-overnight-dark.html](mockups/detail-overnight-dark.html) · [detail-overnight-light.html](mockups/detail-overnight-light.html)
- Stock Detail Daily Pause — Monday `8:30 PM EST` (Dark): [detail-paused-dark.html](mockups/detail-paused-dark.html)
- Stock Detail Holiday — MLK Day Monday `2:00 PM EST` (Light): [detail-holiday-light.html](mockups/detail-holiday-light.html)
- Watchlist Overnight (Dark / Light): [list-overnight-dark.html](mockups/list-overnight-dark.html) · [list-overnight-light.html](mockups/list-overnight-light.html)
- Widgets Overnight (`4×4`, `2×4`, `2×2` Dark / Light): [widget-4x4-overnight-dark.html](mockups/widget-4x4-overnight-dark.html) · [widget-4x4-overnight-light.html](mockups/widget-4x4-overnight-light.html) · [widget-2x4-overnight-dark.html](mockups/widget-2x4-overnight-dark.html) · [widget-2x4-overnight-light.html](mockups/widget-2x4-overnight-light.html) · [widget-2x2-overnight-dark.html](mockups/widget-2x2-overnight-dark.html) · [widget-2x2-overnight-light.html](mockups/widget-2x2-overnight-light.html)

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

| Calendar Pattern | Closed Window (ET) | Next Trade Date Open (ET) | Detail Trade-Date / Reopen String |
|---|---|---|---|
| **Monday Holiday** *(MLK Day, Presidents' Day, Memorial Day, Labor Day)* | Fri `8:00 PM` → Mon `9:00 PM` (no Sunday 9:00 PM overnight) | **Mon `9:00 PM`** (opens **Tuesday** trade date) | Mon daytime: **`Holiday · Tue Jan 19 trading day starts 9:00 PM tonight`** *(Sat/Sun prior: `Holiday weekend · Tue Jan 19 trading day starts Mon Jan 18, 9:00 PM`)* |
| **Tue–Thu Holiday** *(Thanksgiving Thu, Juneteenth, mid-week July 4 / Christmas / New Year's)* | Prior day `8:00 PM` → Holiday `9:00 PM` (no overnight into holiday daytime) | **Holiday `9:00 PM`** (opens **next weekday** trade date) | Holiday daytime: **`Holiday · Fri Nov 27 trading day starts 9:00 PM tonight`** *(Prior evening 8–9 PM+: `Holiday · Fri Nov 27 trading day starts Thu Nov 26, 9:00 PM`)* |
| **Friday Holiday** *(Good Friday, Fri-observed July 4 / Christmas / New Year's)* | Thu `8:00 PM` → Sun `9:00 PM` (follows weekend pattern) | **Sun `9:00 PM`** (opens **Monday** trade date) | Fri daytime: **`Holiday · Mon Apr 5 trading day starts Sun 9:00 PM`** *(Sun daytime prior to 9 PM: `Mon Apr 5 trading day starts 9:00 PM tonight`)* |
| **Early-Close Day** *(July 3, Day after Thanksgiving, Dec 24)* | Regular closes **`1:00 PM`**; Post `1:00 – 5:00 PM`; Pause `5:00 – 9:00 PM` (Mon–Thu) or weekend (Fri) | `9:00 PM` (Mon–Thu) or `Sun 9:00 PM` (Fri) | Pre/Regular: amber chip **`Early close 1:00 PM`** · Post `1–5 PM`: **`Early close · After hours ends 5:00 PM ET`** · Mon–Thu pause `5–9 PM`: **`<Next Day> trading day starts 9:00 PM tonight`** |

### 2.4 Authoritative Regulatory & Exchange Sources
- NYSE Extended Hours Trading FAQ: `https://www.nyse.com/publicdocs/nyse/NYSE_Extended_Hours_Trading_FAQ.pdf`
- NYSE Arca Equities Rule Interpretation RM-26-08 (11.10.2026): `https://www.nyse.com/publicdocs/nyse/markets/nyse-arca/rule-interpretations/2026/Extended_Hours_Trading_(Arca_Equities)_(11.10.2026).pdf`
- Nasdaq Global Trading Hours FAQs: `https://www.nasdaq.com/docs/nasdaq-global-trading-hours-faqs`
- Nasdaq Stock Market Holiday Schedule: `https://www.nasdaq.com/market-activity/stock-market-holiday-schedule`

---

## 3. Official OHLC Invariant, Overnight Last-Sale Line & Stale-Feed Honesty

1. **Official Regular-Session Price & OHLC Only**:
   - The Stock Detail hero price (`36sp` Bold), primary regular delta (`At close · <EEE MMM d>` / `Today`), Key Statistics (`Open`, `Prev Close`, `Day High`, `Day Low`, `Volume` — explicitly scoped by the panel header `Regular session · <EEE MMM d>`), Watchlist primary price & `%` capsule, and Widget primary price & `%` capsule **always** come from the official regular session (`regularMarketPrice`, `chartPreviousClose`).
   - Extended (`Overnight`, `Pre-Market`, `After Hours`) prints are displayed **separately** and never overwrite official regular OHLC or regular `%` change.
   - Extended delta formula: `extendedChange = extendedPrice - officialRegularClose`, `extendedChangePercent = (extendedChange / officialRegularClose) * 100`.
     - Example (`NVDA`, Sun Dec 6, 2026 `10:48 PM EST`, **Mon Dec 7 trading day**): Official Fri Dec 4 close `138.81` (`-11.76`, `-7.81%` vs prev close `150.57`); Overnight quote `138.07` → Overnight delta **`-0.74 (-0.53%)`**.
2. **Overnight Chart Source (`Nasdaq last sale`) & Zero Fabricated Candles**:
   - Yahoo Finance `/v8/finance/chart` returns `pre`, `regular`, and `post` intraday OHLCV candles and **returns NO overnight (`9:00 PM – 4:00 AM`) candles**.
   - Overnight header quotes come from Yahoo (`overnightPrice=true`, Blue Ocean ATS) with Nasdaq/Google fallback (`docs/data-sources.md`). The overnight `1D` chart trace comes from Nasdaq's chart endpoint (`api.nasdaq.com/api/quote/{symbol}/chart`), rendered as a real **`1.5dp` indigo polyline** (with `2.5dp`-radius dots for isolated points and unbridged breaks across gaps `> 5 min`) inside the left-most `OVERNIGHT` zone (`9:00 PM D-1 → 3:55/4:00 AM D`).
   - **Strict UI Rules**:
     - **Never invent, flat-fill, or synthesize overnight candles**, and **never** plot Friday's candles inside Monday's `1D` chart during Sunday overnight.
     - **Never float a text box or card over the plot center.** All source attribution, `"through H:MM PM"` freshness, and empty-state explanations live in the **under-chart caption row** directly beneath the X-axis (left: source/freshness/empty caption; right: `Overnight / Pre / Post` legend). When an `OVERNIGHT` band has zero prints, an optional ultra-quiet corner hint (`9.5sp` Medium, `color.text.tertiary`, `alpha = 0.80`: `"No chart prints yet"` during active overnight or `"No overnight prints"` on completed days) may sit in the **bottom-left corner** of the `OVERNIGHT` band (`y = 179dp`, clear of the plot center and baseline).
3. **Stale Overnight Chart Feed Rule (`> 10 min` Behind Header Quote)**:
   - Because the Nasdaq last-sale chart endpoint can lag behind the live Blue Ocean / Yahoo overnight quote (for example, Nasdaq chart points end at `9:02 PM` while the header quote is `Sun 10:48 PM EST`), compare `lag = headerOvernightQuoteTime - lastOvernightChartPointTime` (or `now - lastOvernightChartPointTime` if no quote timestamp exists).
   - **Threshold**: **`lag > 10 minutes` (`600 seconds`)** triggers the **stale feed label**.
   - **Header quote stays current**: Never downgrade, dim, or hide the live header overnight quote (`138.07 -0.74 (-0.53%)` / `Mon Dec 7 trading day · Sun 10:48 PM EST`) because the chart feed lags.
   - **Chart plot behavior**: Terminate the Nasdaq last-sale trace honestly at `lastOvernightChartPointTime` (`9:02 PM`) with a crisp `2.5dp` indigo endpoint dot; draw the vertical `1.25dp` solid indigo "now" marker at current ET time (`10:48 PM`), leaving the unprinted gap (`9:02 PM → 10:48 PM`) visibly unbridged.
   - **Under-chart caption (left side)**:
     - **Fresh (`lag <= 10 min`)**: `Nasdaq last sale · through <h:mm a>` (e.g. `Nasdaq last sale · through 9:58 PM`), `10.5sp` Medium (`500`) `tnum`, `color.text.secondary`.
     - **Stale (`lag > 10 min`)**: `5dp` amber dot (`color.chart.staleDot`) + `4dp` gap + **`Nasdaq last sale · through 9:02 PM`**, `10.5sp` **SemiBold (`600`)** `tnum`, `color.chart.staleText` (`#FFB340` Dark / `#8A5A00` Light — non-polarity amber, never conflicts with `invertGainLoss`).
     - **No overnight chart points yet (`0` points)**: `No overnight chart data yet`, `10.5sp` Medium (`500`), `color.text.tertiary`.

---

## 4. Master Session States & General-Case Reopen String Matrix

Every state below specifies exact copy, chip token group (`color.session.*` from [tokens.json](tokens.json)), vector glyph, and display surfaces. Gain/loss deltas always honor global `invertGainLoss` (colors swap; `+`/`-` signs never flip).

### 4.1 Active & Closed Session Header States (Round 3c Unambiguous Trade-Date vs. Wall-Clock Separation)

**Rule (Round 3c / v0.1.8)**: Never place an unqualified trade date directly next to an unqualified wall-clock time (e.g., `"☾ Overnight · Mon Dec 7 · 10:48 PM EST"` is **FORBIDDEN** because it reads as Monday 10:48 PM instead of Sunday 10:48 PM). Always qualify the trade date with **`trading day`** (in `zh-CN`: **`交易日`**; never abbreviate to bare `"day"` per v0.1.8 [round7-v018.md](round7-v018.md) §5) and prefix every wall-clock timestamp with its **calendar weekday `EEE`** (`Sun 10:48 PM EST`, `Mon 7:12 AM EST`, `Fri 7:59 PM EST`). On Stock Detail, keep the extended price + delta clean on Line 3 and place the paired **`<TradeDate> trading day · <WallClock>`** string on Line 4 so both are unmistakable and never wrap awkwardly on narrow Fold cover screens.

| State | Regular Change Context Label (Detail) | Secondary Line Chip Label | Chip Token Group | Chip Glyph (`10dp` / `11dp`) | Exact Secondary Line Content (Stock Detail, Line 3) | Detail Trade-Date / Reopen Meta Line (Line 4) | Key Statistics Panel Label |
|---|---|---|---|---|---|---|---|
| **`REGULAR`** *(normal day)* | `Today` | *(none)* | — | *(none)* | *(omitted — clean 2-line lockup)* | *(omitted — calendar date = trade date)* | `Regular session · Mon Dec 7` |
| **`REGULAR`** *(early-close day)* | `Today` | `Early close 1:00 PM` | `session.earlyClose` | `clock` (`10dp`) | `[Early close 1:00 PM]` `Closes 1:00 PM · Post ends 5:00 PM` | `Fri Nov 27 trading day · Fri 11:00 AM EST` | `Regular session · Fri Nov 27` |
| **`OVERNIGHT`** *(quote available)* | `At close · Fri Dec 4` | `Overnight` | `session.overnight` | `moon` (`10dp` / `11dp`) | `[☾ Overnight]` `138.07` `-0.74 (-0.53%)` | **`Mon Dec 7 trading day · Sun 10:48 PM EST`** *(indigo dot)* | `Regular session · Fri Dec 4` |
| **`OVERNIGHT`** *(no overnight quote)* | `At close · Fri Dec 4` | `Overnight` | `session.overnight` | `moon` (`10dp`) | `[☾ Overnight]` `No overnight trades yet` | **`Mon Dec 7 trading day · Sun 10:48 PM EST`** *(indigo dot)* | `Regular session · Fri Dec 4` |
| **`PRE_MARKET`** | `At close · Fri Dec 4` | `Pre-Market` | `session.preMarket` | `sunrise` (`10dp` / `11dp`) | `[☀ Pre-Market]` `139.40` `+0.59 (+0.43%)` *(add `[Early close 1:00 PM]` on early-close days)* | **`Mon Dec 7 trading day · Mon 7:12 AM EST`** *(cyan dot)* | `Regular session · Fri Dec 4` |
| **`AFTER_HOURS`** | `At close · Fri Dec 4` | `After Hours` | `session.afterHours` | `twilight` (`10dp` / `11dp`) | `[◐ After Hours]` `138.45` `-0.36 (-0.26%)` | **`Fri Dec 4 trading day · Fri 7:59 PM EST`** *(violet dot; early close appends `· Ends 5:00 PM`)* | `Regular session · Fri Dec 4` |
| **`PAUSED`** *(Mon–Thu 8–9 PM ET)* | `At close · Mon Dec 7` | `Market closed` | `session.closed` *(edge hatch uses `session.paused`)* | *(none)* | `[Market closed]` **`Mon 8:30 PM EST`** | **`Paused · Tue Dec 8 trading day starts 9:00 PM tonight`** | `Regular session · Mon Dec 7` |
| **`HOLIDAY_DAYTIME`** *(Mon–Thu holiday)* | `At close · Fri Jan 15` | `Market closed` | `session.closed` | *(none)* | `[Market closed]` **`MLK Day · Mon 2:00 PM EST`** | **`Holiday · Tue Jan 19 trading day starts 9:00 PM tonight`** | `Regular session · Fri Jan 15` |
| **`HOLIDAY_FRIDAY`** *(Fri holiday)* | `At close · Thu Apr 1` | `Market closed` | `session.closed` | *(none)* | `[Market closed]` **`Good Friday · Fri 2:00 PM EDT`** | **`Holiday · Mon Apr 5 trading day starts Sun 9:00 PM`** | `Regular session · Thu Apr 1` |
| **`WEEKEND_CLOSED`** *(Fri 8 PM–Sun 9 PM)* | `At close · Fri Dec 4` | `Market closed` | `session.closed` | *(none)* | `[Market closed]` **`Weekend · Sat 2:00 PM EST`** *(or `Sun 2:00 PM EST`)* | See §4.2 general-case matrix (`Mon Dec 7 trading day starts Sun 9:00 PM` / `... starts 9:00 PM tonight` / `Holiday weekend · Tue Jan 19 trading day starts Mon Jan 18, 9:00 PM`) | `Regular session · Fri Dec 4` |

### 4.2 General-Case Reopen & Next-Trading-Day String Matrix (No Ambiguous `"opens 9:00 PM"`)

**Why `"Tue Dec 8 opens 9:00 PM"` is forbidden**: Readers parse `"Tue Dec 8 opens 9:00 PM"` as *Tuesday at 9:00 PM*, when in fact Tuesday Dec 8's trading day begins on **Monday at 9:00 PM ET**. Always separate the **trading day name (`<D_next>`)** from the **calendar evening when it starts (`tonight` vs. `<D_open>`)**, and always pair any displayed wall-clock time with its **calendar weekday (`EEE`)**.

Let `today` = current ET calendar date (`LocalDate`), `D_open` = ET calendar date of the next `9:00 PM ET` overnight open, and `D_next` = next trade date (`D_open + 1` calendar day):
- **Rule A — Reopen same calendar evening (`D_open == today`)**: `<Prefix> · <D_next:EEE MMM d> trading day starts 9:00 PM tonight`
- **Rule B — Reopen standard Sunday evening (`D_open > today`, `D_open` is the upcoming Sunday with no holiday shift)**: `<Prefix> · <D_next:EEE MMM d> trading day starts Sun 9:00 PM`
- **Rule C — Reopen later calendar evening shifted by holiday (`D_open > today`, `D_open` is not the normal upcoming Sunday)**: `<Prefix> · <D_next:EEE MMM d> trading day starts <D_open:EEE MMM d>, 9:00 PM`

| Scenario (Example Clock in ET) | `D_open == today`? | Stock Detail Trade-Date / Reopen Line (Line 4) | Watchlist Header Strip (Full / Compact) | `4×4` Widget Header + Footer | `2×4` / `2×2` Widget Footer |
|---|---|---|---|---|---|
| **Daily Pause — Mon–Thu 8:00–9:00 PM** *(Mon Dec 7, 8:30 PM)* | Yes | **`Paused · Tue Dec 8 trading day starts 9:00 PM tonight`** | Full: `[Paused]` `Tue Dec 8 trading day starts 9:00 PM tonight · Mon 8:30 PM EST`<br>Compact: `[Paused]` `Tue Dec 8 starts 9 PM tonight · Mon 8:30 PM` | Header: `Stocks Dec 7` \| `[Paused] Mon 8:30 PM ↻`<br>Footer: `Close · Mon Dec 7` \| `Tue Dec 8 starts 9 PM tonight` | `2×4`: `Paused · Starts 9 PM tonight` \| `Mon 8:30 PM ↻`<br>`2×2`: `Paused · 9 PM` \| `Close · Mon Dec 7` *(`W1`: `Mon Dec 7`)* |
| **Holiday Eve Pause — Night Before Tue–Thu Holiday** *(Wed Nov 25, 8:30 PM before Thanksgiving)* | No (`Thu Nov 26`) | **`Holiday · Fri Nov 27 trading day starts Thu Nov 26, 9:00 PM`** | Full: `[Market closed]` `Holiday · Fri Nov 27 trading day starts Thu Nov 26, 9:00 PM · Wed 8:30 PM EST`<br>Compact: `[Market closed]` `Holiday · Starts Thu 9 PM · Wed 8:30 PM` | Header: `Stocks Nov 25` \| `[Closed] Wed 8:30 PM ↻`<br>Footer: `Close · Wed Nov 25` \| `Holiday · Starts Thu 9 PM` | `2×4`: `Holiday · Starts Thu 9 PM` \| `Wed 8:30 PM ↻`<br>`2×2`: `Holiday · Thu 9p` \| `Close · Wed Nov 25` *(`W1`: `Wed Nov 25`)* |
| **Mon–Thu Holiday Daytime** *(MLK Mon Jan 18, 2027, 2:00 PM)* | Yes | **`Holiday · Tue Jan 19 trading day starts 9:00 PM tonight`** | Full: `[Market closed]` `Holiday · Tue Jan 19 trading day starts 9:00 PM tonight · Mon 2:00 PM EST`<br>Compact: `[Market closed]` `Holiday · Starts 9 PM tonight · Mon 2:00 PM` | Header: `Stocks Jan 18` \| `[Closed] Mon 2:00 PM ↻`<br>Footer: `Close · Fri Jan 15` \| `Holiday · Starts 9 PM tonight` | `2×4`: `Holiday · Starts 9 PM tonight` \| `Mon 2:00 PM ↻`<br>`2×2`: `Holiday · 9 PM` \| `Close · Fri Jan 15` *(`W1`: `Fri Jan 15`)* |
| **Tue–Thu Holiday Daytime** *(Thanksgiving Thu Nov 26, 2:00 PM)* | Yes | **`Holiday · Fri Nov 27 trading day starts 9:00 PM tonight`** | Full: `[Market closed]` `Holiday · Fri Nov 27 trading day starts 9:00 PM tonight · Thu 2:00 PM EST`<br>Compact: `[Market closed]` `Holiday · Starts 9 PM tonight · Thu 2:00 PM` | Header: `Stocks Nov 26` \| `[Closed] Thu 2:00 PM ↻`<br>Footer: `Close · Wed Nov 25` \| `Holiday · Starts 9 PM tonight` | `2×4`: `Holiday · Starts 9 PM tonight` \| `Thu 2:00 PM ↻`<br>`2×2`: `Holiday · 9 PM` \| `Close · Wed Nov 25` *(`W1`: `Wed Nov 25`)* |
| **Weekend — Fri 8:00 PM through Sat 11:59 PM** *(Sat Dec 5, 2:00 PM)* | No (`Sun Dec 6`) | **`Mon Dec 7 trading day starts Sun 9:00 PM`** | Full: `[Market closed]` `Mon Dec 7 trading day starts Sun 9:00 PM · Sat 2:00 PM EST`<br>Compact: `[Market closed]` `Mon Dec 7 starts Sun 9 PM · Sat 2:00 PM` | Header: `Stocks Dec 5` \| `[Closed] Sat 2:00 PM ↻`<br>Footer: `Close · Fri Dec 4` \| `Mon Dec 7 starts Sun 9 PM` | `2×4`: `Closed · Starts Sun 9 PM` \| `Sat 2:00 PM ↻`<br>`2×2`: `Closed · Sun 9p` \| `Close · Fri Dec 4` *(`W1`: `Fri Dec 4`)* |
| **Weekend — Sunday Daytime before 9:00 PM** *(Sun Dec 6, 2:00 PM)* | Yes | **`Mon Dec 7 trading day starts 9:00 PM tonight`** | Full: `[Market closed]` `Mon Dec 7 trading day starts 9:00 PM tonight · Sun 2:00 PM EST`<br>Compact: `[Market closed]` `Mon Dec 7 starts 9 PM tonight · Sun 2:00 PM` | Header: `Stocks Dec 6` \| `[Closed] Sun 2:00 PM ↻`<br>Footer: `Close · Fri Dec 4` \| `Mon Dec 7 starts 9 PM tonight` | `2×4`: `Closed · Starts 9 PM tonight` \| `Sun 2:00 PM ↻`<br>`2×2`: `Closed · 9 PM` \| `Close · Fri Dec 4` *(`W1`: `Fri Dec 4`)* |
| **Long Holiday Weekend — Fri 8 PM through Sun before Mon Holiday** *(Sun Jan 17, 2027, 2:00 PM before MLK)* | No (`Mon Jan 18`) | **`Holiday weekend · Tue Jan 19 trading day starts Mon Jan 18, 9:00 PM`** | Full: `[Market closed]` `Holiday weekend · Tue Jan 19 trading day starts Mon Jan 18, 9:00 PM · Sun 2:00 PM EST`<br>Compact: `[Market closed]` `Holiday · Starts Mon 9 PM · Sun 2:00 PM` | Header: `Stocks Jan 17` \| `[Closed] Sun 2:00 PM ↻`<br>Footer: `Close · Fri Jan 15` \| `Holiday · Starts Mon 9 PM` | `2×4`: `Holiday · Starts Mon 9 PM` \| `Sun 2:00 PM ↻`<br>`2×2`: `Closed · Mon 9p` \| `Close · Fri Jan 15` *(`W1`: `Fri Jan 15`)* |
| **Friday Holiday Daytime** *(Good Friday Apr 2, 2027, 2:00 PM)* | No (`Sun Apr 4`) | **`Holiday · Mon Apr 5 trading day starts Sun 9:00 PM`** | Full: `[Market closed]` `Holiday · Mon Apr 5 trading day starts Sun 9:00 PM · Fri 2:00 PM EDT`<br>Compact: `[Market closed]` `Holiday · Starts Sun 9 PM · Fri 2:00 PM` | Header: `Stocks Apr 2` \| `[Closed] Fri 2:00 PM ↻`<br>Footer: `Close · Thu Apr 1` \| `Holiday · Starts Sun 9 PM` | `2×4`: `Holiday · Starts Sun 9 PM` \| `Fri 2:00 PM ↻`<br>`2×2`: `Holiday · Sun 9p` \| `Close · Thu Apr 1` *(`W1`: `Thu Apr 1`)* |
| **Early Close — Pre-Market & Regular** *(Fri Nov 27, 11:00 AM)* | N/A (open) | **`Fri Nov 27 trading day · Fri 11:00 AM EST`** *(Line 3 chip: `[Early close 1:00 PM] Closes 1:00 PM · Post ends 5:00 PM`)* | Full: `[Early close 1:00 PM]` `Fri Nov 27 trading day · Fri 11:00 AM EST`<br>Compact: `[Early close 1:00 PM]` `Closes 1:00 PM · Fri 11:00 AM` | Header: `Stocks Nov 27` \| `[1:00 PM] Fri 11:00 AM ↻`<br>Footer: `Early close · Regular ends 1:00 PM` | `2×4`: `Early close 1:00 PM ET` \| `Fri 11:00 AM ↻`<br>`2×2`: `Early close` \| `1:00 PM ET` |
| **Early Close — After Hours `1:00–5:00 PM`** *(Fri Nov 27, 3:20 PM)* | N/A (open) | **`Fri Nov 27 trading day · Fri 3:20 PM EST · Ends 5:00 PM`** | Full: `[◐ After Hours]` `Fri Nov 27 trading day · Fri 3:20 PM EST · Ends 5:00 PM`<br>Compact: `[◐ After Hours]` `Fri Nov 27 day · Fri 3:20 PM` | Header: `Stocks Nov 27` \| `[◐ After Hours] Fri 3:20 PM ↻`<br>Footer: `Close · Fri Nov 27` \| `◐ Ends 5:00 PM ET` | `2×4`: `◐ Post · Close · Fri Nov 27` \| `Fri 3:20 PM ↻`<br>`2×2`: `◐ Post · 5 PM` \| `Close · Fri Nov 27` *(`W1`: `Fri Nov 27`)* |
| **Early Close — Post-5 PM Pause (Mon–Thu before trading day)** | Yes | **`Paused · <D_next:EEE MMM d> trading day starts 9:00 PM tonight`** | Full: `[Paused]` `<D_next> trading day starts 9:00 PM tonight · <EEE> 6:15 PM EST`<br>Compact: `[Paused]` `Starts 9 PM tonight · <EEE> 6:15 PM` | Header: `Stocks <MMM d>` \| `[Paused] <EEE> 6:15 PM ↻`<br>Footer: `Close · <EEE MMM d>` \| `<D_next> starts 9 PM tonight` | `2×4`: `Paused · Starts 9 PM tonight` \| `<EEE> 6:15 PM ↻`<br>`2×2`: `Paused · 9 PM` \| `Close · <EEE MMM d>` *(`W1`: `<EEE MMM d>`)* |
| **Early Close — Post-5 PM before Fri Holiday / Weekend** *(Thu Dec 24, 6:00 PM before Christmas)* | No (`Sun Dec 27`) | **`Holiday · Mon Dec 28 trading day starts Sun Dec 27, 9:00 PM`** *(normal Fri early close: `Mon Nov 30 trading day starts Sun 9:00 PM`)* | Full: `[Market closed]` `Holiday · Mon Dec 28 trading day starts Sun Dec 27, 9:00 PM · Thu 6:00 PM EST`<br>Compact: `[Market closed]` `Holiday · Starts Sun 9 PM · Thu 6:00 PM` | Header: `Stocks Dec 24` \| `[Closed] Thu 6:00 PM ↻`<br>Footer: `Close · Thu Dec 24` \| `Holiday · Starts Sun 9 PM` | `2×4`: `Closed · Starts Sun 9 PM` \| `Thu 6:00 PM ↻`<br>`2×2`: `Closed · Sun 9p` \| `Close · Thu Dec 24` *(`W1`: `Thu Dec 24`)* |

### 4.3 Round 3c Tight String Matrix (Session × Full / Compact / Compact-Widget)

Single-source reference for every session state across full-width screens (`>= 360dp`), compact widths (`< 360dp` Fold cover / `fontScale >= 1.2×`), and home-screen widgets (`4×4`, `2×4`, `2×2`). Every string formats strictly in **`en-US` (`Locale.US`)** and **`America/New_York` (`EST`/`EDT`)**.

| Session / Label | Full (`>= 360dp` List Header / Detail Prose) | Compact (`< 360dp` Fold Cover / Tight Width) | Compact-Widget (`4×4` / `2×4` / `2×2`) |
|---|---|---|---|
| **Overnight** *(Sun Dec 6 `10:48 PM EST`)* | `☾ Overnight · Mon Dec 7 trading day · Sun 10:48 PM EST` *(List chip + text; Detail L4: `Mon Dec 7 trading day · Sun 10:48 PM EST`)* | `☾ Overnight · Mon Dec 7 trading day · Sun 10:48 PM` | **`4×4`**: Hdr `Stocks Dec 7` \| `[☾ Overnight] Sun 10:48 PM ↻` · Ftr `Close · Fri Dec 4` \| `☾ Mon Dec 7 trading day` *(W3 & W4 unified in v0.1.8)*<br>**`2×4`**: Ftr `☾ Mon Dec 7 trading day · Close · Fri Dec 4` \| `Sun 10:48 PM ↻` *(W3: `☾ Dec 7 trading day · Fri Dec 4`)*<br>**`2×2`**: Ftr `☾ Overnight` \| `Close · Fri Dec 4` *(wide date: `☾ Night`; W1 `< 155dp`: `☾ Night` \| `Fri Dec 4`)* |
| **Pre-Market** *(Mon Dec 7 `7:12 AM EST`)* | `☀ Pre-Market · Mon Dec 7 trading day · Mon 7:12 AM EST` *(Detail L4: `Mon Dec 7 trading day · Mon 7:12 AM EST`)* | `☀ Pre-Market · Mon Dec 7 trading day · Mon 7:12 AM` | **`4×4`**: Hdr `Stocks Dec 7` \| `[☀ Pre-Market] Mon 7:12 AM ↻` · Ftr `Close · Fri Dec 4` \| `☀ Mon Dec 7 trading day`<br>**`2×4`**: Ftr `☀ Mon Dec 7 trading day · Close · Fri Dec 4` \| `Mon 7:12 AM ↻` *(W3: `☀ Dec 7 trading day · Fri Dec 4`)*<br>**`2×2`**: Ftr `☀ Pre-Market` \| `Close · Fri Dec 4` *(W1: `☀ Pre` \| `Fri Dec 4`)* |
| **After Hours** *(Fri Dec 4 `7:59 PM EST`)* | `◐ After Hours · Fri Dec 4 trading day · Fri 7:59 PM EST` *(Detail L4: `Fri Dec 4 trading day · Fri 7:59 PM EST`)* | `◐ After Hours · Fri Dec 4 trading day · Fri 7:59 PM` | **`4×4`**: Hdr `Stocks Dec 4` \| `[◐ After Hours] Fri 7:59 PM ↻` · Ftr `Close · Fri Dec 4` \| `◐ Fri Dec 4 trading day`<br>**`2×4`**: Ftr `◐ Post · Close · Fri Dec 4` \| `Fri 7:59 PM ↻`<br>**`2×2`**: Ftr `◐ After Hours` \| `Close · Fri Dec 4` *(W1: `◐ Post` \| `Fri Dec 4`)* |
| **At close** *(Regular-close baseline)* | Detail: `At close · Fri Dec 4` · Stats: `Regular session · Fri Dec 4` · List strip L2: `Capsules: Close · Fri Dec 4` | Detail: `At close · Fri Dec 4` · List L2: `Close · Fri Dec 4` | **`4×4`**: `Close · Fri Dec 4`<br>**`2×4`**: `Close · Fri Dec 4`<br>**`2×2`**: `Close · Fri Dec 4` *(W1 `< 155dp` documented shortest form: `Fri Dec 4` — never `"Close · Fri 4"` or `"Close · Dec 4"`)* |
| **Paused** *(Mon Dec 7 `8:30 PM EST`)* | `Paused · Tue Dec 8 trading day starts 9:00 PM tonight · Mon 8:30 PM EST` *(Detail L3: `[Market closed] Mon 8:30 PM EST`, L4: `Paused · Tue Dec 8 trading day starts 9:00 PM tonight`)* | `Paused · Tue Dec 8 starts 9 PM tonight · Mon 8:30 PM` | **`4×4`**: Hdr `Stocks Dec 7` \| `[Paused] Mon 8:30 PM ↻` · Ftr `Close · Mon Dec 7` \| `Tue Dec 8 starts 9 PM tonight`<br>**`2×4`**: Ftr `Paused · Starts 9 PM tonight` \| `Mon 8:30 PM ↻`<br>**`2×2`**: Ftr `Paused · 9 PM` \| `Close · Mon Dec 7` *(W1: `Paused · 9 PM` \| `Mon Dec 7`)* |
| **Market closed (Weekend)** *(Sat Dec 5 `2:00 PM EST` / Sun Dec 6 `2:00 PM EST`)* | Sat: `Market closed · Mon Dec 7 trading day starts Sun 9:00 PM · Sat 2:00 PM EST`<br>Sun: `Market closed · Mon Dec 7 trading day starts 9:00 PM tonight · Sun 2:00 PM EST` | Sat: `Market closed · Mon Dec 7 starts Sun 9 PM · Sat 2:00 PM`<br>Sun: `Market closed · Mon Dec 7 starts 9 PM tonight · Sun 2:00 PM` | **`4×4`**: Hdr `Stocks Dec 5` \| `[Closed] Sat 2:00 PM ↻` · Ftr `Close · Fri Dec 4` \| `Mon Dec 7 starts Sun 9 PM` *(Sun: `... starts 9 PM tonight`)*<br>**`2×4`**: Ftr `Closed · Starts Sun 9 PM` \| `Sat 2:00 PM ↻` *(Sun: `Closed · Starts 9 PM tonight` \| `Sun 2:00 PM ↻`)*<br>**`2×2`**: Ftr `Closed · Sun 9p` \| `Close · Fri Dec 4` *(Sun: `Closed · 9 PM` \| `Close · Fri Dec 4`; W1: drop `Close · ` → `Fri Dec 4`)* |
| **Holiday** *(MLK Mon Jan 18 `2:00 PM EST` / Good Friday Apr 2 `2:00 PM EDT`)* | Mon–Thu: `Holiday · Tue Jan 19 trading day starts 9:00 PM tonight · Mon 2:00 PM EST`<br>Fri: `Holiday · Mon Apr 5 trading day starts Sun 9:00 PM · Fri 2:00 PM EDT` | Mon–Thu: `Holiday · Tue Jan 19 starts 9 PM tonight · Mon 2:00 PM`<br>Fri: `Holiday · Mon Apr 5 starts Sun 9 PM · Fri 2:00 PM` | **`4×4`**: Hdr `Stocks Jan 18` \| `[Closed] Mon 2:00 PM ↻` · Ftr `Close · Fri Jan 15` \| `Holiday · Starts 9 PM tonight`<br>**`2×4`**: Ftr `Holiday · Starts 9 PM tonight` \| `Mon 2:00 PM ↻`<br>**`2×2`**: Ftr `Holiday · 9 PM` \| `Close · Fri Jan 15` *(Fri holiday: `Holiday · Sun 9p` \| `Close · Thu Apr 1`; W1: drop `Close · `)* |

### 4.4 Stock Detail Header Additions (Schedule Line & Trade-Date Label)
- **Schedule Line (in Ticker Identity Block, directly beneath Company Name, `marginTop = 3dp`)**:
  - Format: **`Schedule: US 23/5 · Nasdaq`** or **`Schedule: US 23/5 · NYSE Arca`** (or non-US venue e.g. `Schedule: TSX · 9:30 AM–4:00 PM ET`, `Schedule: Crypto · 24/7`).
  - Style: `11.5sp` Medium (`500`), `LH 15sp`, `color.text.tertiary` (`#636366` D / `#8E8E93` L), single line with `TextOverflow.Ellipsis`. Omitted on unavailable tickers (`SPCX`).
- **Trade-Date / Wall-Clock / Reopen Meta Line (in Price/Session Header Block, `marginTop = 5dp` beneath the Extended/Status line)**:
  - Always shown during **`OVERNIGHT`**, **`PRE_MARKET`**, and **`AFTER_HOURS`** (`<EEE MMM d> trading day · <EEE h:mm a z>`, e.g. `Mon Dec 7 trading day · Sun 10:48 PM EST`, `Mon Dec 7 trading day · Mon 7:12 AM EST`, `Fri Dec 4 trading day · Fri 7:59 PM EST` with session-colored `5dp` dot) and during **`PAUSED` / `HOLIDAY` / `WEEKEND_CLOSED`** (using §4.2–4.3 exact strings with `color.text.tertiary` dot).
  - Visual treatment: `5dp` circular indicator dot + `6dp` gap + `12sp` Medium (`500`), `LH 16sp`, `color.text.secondary` (wraps cleanly to 2 lines on `< 345dp` Fold cover if needed; never truncates the start time or wall-clock weekday).
- **Session Chip Geometry & Glyphs**:
  - Height: `20dp` (`size.sessionChipHeight`), radius: `6dp` (`radius.capsule`), horizontal padding: `7dp`, border: `0.5dp` (`color.session.<key>.chipBorder`), fill: `color.session.<key>.chipBg`.
  - Label: `type.sessionChip` (`11sp` SemiBold, `LH 14sp`, `color.session.<key>.chipText`).
  - Optional leading glyph (`10dp × 10dp`, `marginEnd = 4dp`, tint `color.session.<key>.glyph`): crescent `moon` (Overnight), `sunrise` (Pre-Market), `twilight` split-circle (After Hours), `clock` (Early Close).
  - Wrap cleanly via Compose `FlowRow(horizontalArrangement = spacedBy(6.dp), verticalArrangement = spacedBy(4.dp))` on narrow `< 345dp` Fold cover screens or `fontScale >= 1.2×`.

### 4.5 Overnight → Pre-Market Handoff State Machine (`3:55–4:00+ AM ET`, v0.1.8)

Because Nasdaq's overnight matching engine stops at `3:55 AM ET` while NYSE Arca continues to `4:00 AM ET` and Pre-Market opens at `4:00 AM ET`, quote acceptance and UI binding follow a strictly **monotonic, idempotent four-state progression (`H1 → H2 → H3 → H4`)** within trade date `D` (full bilingual copy matrix in [round7-v018.md](round7-v018.md) §2):

1. **`H1` Active Overnight** (`9:00 PM D-1 <= now < 3:55 AM D` Nasdaq; `< 4:00 AM D` Arca):
   - Accept overnight prints in `[window.start, window.overnightEnd)` with `stamp <= now`.
   - **Monotonic retention**: Once a valid overnight print is accepted, a subsequent poll returning `print == null` or an older timestamp **must never** overwrite the held print.
2. **`H2` Nasdaq Handoff Window** (`3:55:00 AM <= now < 4:00:00 AM`, Nasdaq listings only; Arca remains in `H1` until `4:00 AM`):
   - `schedule.session` stays `Session.OVERNIGHT`.
   - Reject *new* prints timestamped `>= 3:55 AM` (`window.overnightEnd`), **and hold the last valid `< 3:55 AM` overnight print idempotently** across every poll until `4:00:00 AM`. Never drop to `"No overnight trades yet"` / `"暂无夜盘成交"` or collapse `74dp` watchlist rows if a valid overnight print exists.
3. **`H3` Pre-Market Waiting** (`4:00:00 AM <= now < 9:30:00 AM`, before first accepted `PRE_MARKET` print):
   - At `4:00:00 AM`, all US 23/5 tickers transition deterministically to `Session.PRE_MARKET`.
   - Render **one stable waiting state** (never alternating back to `OVERNIGHT` or `"No overnight trades yet"`):
     - **Stock List (`74dp` — zero row-height jump)**: `☀ Pre-Market` | `Awaiting quote` (`☀ 盘前` | `等待报价`) for eligible rows with `quote != null` (unavailable `SPCX` stays `68dp`).
     - **Stock Detail**: `[☀ Pre-Market] Awaiting quote` (`[☀ 盘前] 等待报价`), with completed overnight chart trace preserved in the `OVERNIGHT` band.
     - **Widgets**: `2×4` & `4×4` show `☀ Pre · Awaiting quote` (`W3`: `☀ Pre · Awaiting`; `zh-CN`: `☀ 盘前 · 等待报价`); `2×2` omits row subtitle (`View.GONE`, centered ticker) while the footer shows `☀ Pre-Market` / `☀ 盘前`.
4. **`H4` Active Pre-Market** (`4:00:00 AM <= now < 9:30:00 AM`, once first `PRE_MARKET` print lands):
   - Replace the waiting copy in place with the live Pre-Market price & delta (zero height jump) and retain it monotonically within `PRE_MARKET` until `9:30:00 AM` `REGULAR`.
   - *(Evaluate both session header and `activePrint` against the same `MarketSchedule` instance per frame so clock boundaries never disagree; apply the same `H3` waiting behavior at `4:00 PM` `AFTER_HOURS` open.)*

---

## 5. `1D` Candlestick Chart Layout, Session Shading, Pause Boundary Decision & Axis Spec

Applies to **`1D` range only** (`1W`, `1M`, `3M`, `1Y`, `5Y` show clean unshaded multi-day candles).

### 5.1 Left-to-Right `1D` Schedule Geometry (Trading Day `D`: `9:00 PM D-1 → 8:00 PM D`)

Every `1D` chart maps the **ticker's resolved trading day `D`** linearly across `plotWidth` (`313dp` on a `393dp` phone). For US 23/5 securities (`1380` minutes = `23h`), the four zones appear strictly left-to-right from `9:00 PM (D-1)` to `8:00 PM (D)`:

All zone fills span from `y = 0` (top of candlestick pane) down to `y = 224dp` (bottom of volume sub-pane), behind gridlines and candlesticks.

| Order (L → R) | Zone | Scheduled Window (ET) | Width Ratio (US 23/5) | Background Fill | Boundary Dividers & Markers | Top Micro-Label (`y = 12dp`) | Candles & Empty-State Treatment |
|---|---|---|---|---|---|---|---|
| **1 (Left)** | **`OVERNIGHT`** | `9:00 PM (D-1) – 3:55 AM (D)` (Nasdaq) / `4:00 AM (D)` (Arca) | **`30.4%`** (`7h / 23h`, `~95dp` on `313dp`) | `color.session.overnight.chartBg` (Dark `#145E5CE6` / Light `#0F4845C7`) | Right boundary (`4:00 AM`, with subtle `3:55 AM` Nasdaq handoff tolerance): `0.75dp` dashed (`2.5/2.5dp`) `color.session.overnight.chartDivider` | `OVERNIGHT` (`9.5sp` SemiBold, `session.overnight.chipText`, `alpha = 0.90`; `NIGHT` if `< 58dp`; offset right of active `now` line if `x_now < 24dp`) | Plot real Nasdaq last-sale points (`1.5dp` indigo line / `2.5dp` isolated dots) from `9:00 PM` through `lastPointTime` (never bridge gaps `> 5 min` or flat-fill to `now`). During active `OVERNIGHT`, show elapsed sliver (`9:00 PM → now`) with `1.25dp` solid indigo vertical `now` marker + top dot. **Never draw a floating box over the plot center.** When 0 overnight prints exist, show only an unobtrusive bottom-left corner hint (`y = 179dp`, `9.5sp` `color.text.tertiary`: `"No chart prints yet"` active / `"No overnight prints"` completed) + the under-chart caption. |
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
  - Pair with the Detail header status (`[Market closed] Mon 8:30 PM EST`), trade-date line (`Paused · Tue Dec 8 trading day starts 9:00 PM tonight`), and under-chart caption left (`[hatch] 8–9 PM pause`).
- **Active `OVERNIGHT` (`9:00 PM D-1 → 4:00 AM D`) & All Other Sessions**:
  - No pause strip is shown on the `1D` chart (and no `Pause` swatch appears in the legend). At `9:00 PM`, the chart cleanly rolls over to trading day `D` starting at `x = 0` (`9 PM`).

### 5.3 Holiday & Weekend `1D` Chart Treatment
- When the market is closed for a **Holiday** (e.g., MLK Day Mon Jan 18, 2027 `2:00 PM EST`) or **Weekend** and Yahoo returns the most recent completed trading day (`Fri Jan 15`), render Friday's full `9 PM (Thu) → 8 PM (Fri)` `1D` layout (`OVERNIGHT` leftmost with subtle bottom-left `"No overnight prints"` if empty + `PRE` + `REGULAR` + `POST`) with **no** pause edge strip.
- Update the OHLC strip above the chart to show the **latest candle** (`Candle · Fri 7:45 PM`), distinct from the Key Statistics panel below (`KEY STATISTICS` | `Regular session · Fri Jan 15`).
- If Yahoo returns `0` candles on a holiday/weekend, render the empty-plot panel: `"Market closed"` + `"No intraday candles yet. Next trading day starts 9:00 PM tonight."` (or exact §4.2 string) + `[View 1W]` pill.

### 5.4 X-Axis Labels & Under-Chart Source Caption + Session Legend (`1D` Only)
- **X-Axis Ticks (`height = 20dp`, `type.chartAxis`, `11sp` Medium `tnum`, `color.chart.axisText`)**:
  - Align ticks directly to the resolved schedule's session boundaries:
    - **US 23/5 standard day (`9 PM D-1 → 8 PM D`)**: **`9 PM`** (`x = 0`, start), **`4 AM`** (`30.4%`, middle), **`9:30`** (`54.3%`, middle — Regular Open), **`4 PM`** (`82.6%`, middle — Regular Close), **`8 PM`** (`100%`, end).
    - **US 23/5 early-close day (`9 PM D-1 → 5 PM D`, 20h)**: **`9 PM`**, **`4 AM`**, **`9:30`**, **`1 PM`**, **`5 PM`**.
    - **Narrow Fold Cover (`< 345dp` width)**: Compact to `9p`, `4a`, `9:30`, `4p`, `8p` if label width would otherwise come within `< 8dp` of a neighbor.
  - Append a subtle **`ET`** unit label right-aligned under the Y-axis gutter (`x = 361dp`, `y = 239dp`, `10sp` Medium, `color.text.tertiary`) — or the resolved venue timezone (`GMT`, `UTC`, etc.) for non-US tickers.
- **Under-Chart Caption & Session Legend Row (`height = 18dp`, `marginTop = 4dp` directly beneath X-axis, `paddingHorizontal = 16dp`, `1D` only)**:
  - Replaces any floating box inside the plot. Uses a single horizontal `Row` (`Arrangement.SpaceBetween`, vertical center; wraps cleanly to 2 compact lines via `FlowRow` on `< 345dp` Fold cover or `fontScale >= 1.2×`):
  - **Left — Source / Freshness / Status Caption (`type.chartCaption`, `10.5sp tnum`)**:
    - Active Overnight (Nasdaq points present, **fresh `<= 10 min`** behind header quote): `Nasdaq last sale · through <h:mm a>` (`500` Medium, `color.text.secondary`).
    - Active Overnight (Nasdaq points present, **stale `> 10 min`** behind header quote): `5dp` amber dot (`color.chart.staleDot`) + **`Nasdaq last sale · through <h:mm a>`** (e.g., `Nasdaq last sale · through 9:02 PM`) (`600` SemiBold, `color.chart.staleText`: `#FFB340` D / `#8A5A00` L).
    - Active Overnight (**0 overnight points yet**): `No overnight chart data yet` (`500` Medium, `color.text.tertiary`).
    - Daily Pause (`8–9 PM` Mon–Thu): `8×8dp` mini pause hatch swatch + `8–9 PM pause` (`500` Medium, `color.text.tertiary`).
    - Holiday / Weekend: `<Holiday Name> · US markets closed` (e.g. `MLK Day · US markets closed`) or `Weekend · US markets closed` (`500` Medium, `color.text.tertiary`).
    - Active Pre / Regular / Post: `Nasdaq overnight · Yahoo candles` (if overnight trace present) or `Yahoo intraday candles` (`500` Medium, `color.text.tertiary`).
  - **Right — Compact Session Legend Swatches (`gap = 10dp`, ordered L → R matching timeline)**:
    - `8×8dp` rounded square (`r = 2dp`, `0.5dp` border `chartDivider`, fill `chipBg`) + `4dp` gap + `10.5sp` Medium `color.text.secondary`: **`Overnight`** (`Night` on `< 360dp`), **`Pre`**, **`Post`**.

---

## 6. Watchlist Row & Widget Behavior (Round 3b / 3c Decisions & Justification)

### 6.1 Widget Header Date & Unambiguous Wall-Clock Decision (`4×4` Widget & List)
- **Decision**: During active trading sessions (`OVERNIGHT`, `PRE_MARKET`, `REGULAR`, `AFTER_HOURS`, `PAUSED`), the `4×4` widget header displays the **official trade date** (`Stocks  Dec 7` during Sunday Dec 6 `10:48 PM` overnight — never `"Dec 6"`), **paired with an explicit weekday wall-clock timestamp (`Sun 10:48 PM ↻`)** and bottom footer **`Close · Fri Dec 4`** (left) · **`☾ Mon Dec 7 trading day`** (right) so trade date and wall-clock time are never confused.
- During `WEEKEND_CLOSED` and `HOLIDAY`, the `4×4` header displays the current local calendar date paired with `[Closed]` and `Sat 2:00 PM ↻` / `Mon 2:00 PM ↻` so a future trading day is never shown as open.
- On the full-screen **Stock List**, the large editorial header retains the local calendar date in **mandatory `en-US` (`Locale.US`)** (`"December 6"`, matching iOS Stocks typography, never system locale `"十二月 6"`), while the compact 2-line session strip (`38dp`) immediately below states:
  - Line 1: **`[☾ Overnight]` `Mon Dec 7 trading day · Sun 10:48 PM EST`** (compact `< 360dp`: `[☾ Overnight]` `Mon Dec 7 day · Sun 10:48 PM`)
  - Line 2: **`Capsules: Close · Fri Dec 4`** (unified regular-close label).

### 6.2 Regular-Session Capsule, Unified `Close · Fri Dec 4` Label & Explicit Extended-Hours UI
- **Decision**: Keep the primary price, `%` capsule, and `1D` sparkline anchored to the **official regular session** across Watchlist rows and all Widgets; unify the regular-close caption to **`Close · <EEE MMM d>`** (`Close · Fri Dec 4`) across **`4×4`**, **`2×4`**, and standard **`2×2` (`W2 >= 155dp`)** widgets (with documented shortest fallback **`Fri Dec 4`** on ultra-narrow `2×2` `W1 < 155dp` — never `"Close · Fri 4"` and never dropping the weekday to `"Close · Dec 4"` unless weekday is already stated on the same line).
- **Justification (3 lines)**:
  1. **Zero sparkline/capsule contradiction**: Locking the primary price, `%` capsule, and `1D` sparkline to the official regular close preserves visual honesty and the official OHLC invariant without conflating Friday's regular drop with Sunday's overnight tick.
  2. **Eliminates moon-icon & close-date ambiguity**: Showing the labeled overnight price/delta in Watchlist, `4×4`, and `2×4` rows — and using the exact unified **`Close · Fri Dec 4`** caption across every widget size alongside weekday-qualified timestamps (`Sun 10:48 PM`) — removes all guesswork.
  3. **Preserves widget density**: Retains exact visible row counts (`2×2` = 3 rows, `2×4` = 3 rows, `4×4` = 6 rows) across phones and Galaxy Z Fold cover/inner screens with zero clipping.

### 6.3 Per-Surface Specification (Watchlist, `4×4`, `2×4`, `2×2`)

| Surface | Header / Strip | Primary Price, `%` Capsule & Sparkline | Explicit Extended-Hours Element (Active Overnight / Pre / Post) | Rows Without Extended Quote (`IBKR`, `SPCX`) | Unified Regular-Baseline Caption |
|---|---|---|---|---|---|
| **Watchlist Row** (`393dp`, `74dp` active ext. / `68dp` normal) | 2-line session strip (`38dp`): L1 `[☾ Overnight] Mon Dec 7 trading day · Sun 10:48 PM EST` *(compact `< 360dp`: `Mon Dec 7 day · Sun 10:48 PM`)* · L2 `Capsules: Close · Fri Dec 4` | Official regular close (`138.81`), regular `%` capsule (`-7.81%`), regular `1D` sparkline | Bottom micro-row (`16dp`, `marginTop = 3dp`): Left `☾ Overnight` (`10.5sp` SemiBold indigo; `☀ Pre-Market` cyan; `◐ After Hours` violet) · Right-aligned under capsule: **`138.07`** (`11sp` SemiBold white `tnum`) + **`-0.53%`** (`11sp` SemiBold semantic `tnum`) | Standard `64–68dp` row, no moon glyph, no extended sub-row | Session strip L2: **`Capsules: Close · Fri Dec 4`** |
| **`4×4` Widget** (`336×346dp`, **6 visible rows**) | `Stocks  Dec 7` (trade date) + `[☾ Overnight]` (`[☾]` on `W3`) + **`Sun 10:48 PM ↻`** | Official regular close (`138.81`), regular `%` capsule (`-7.81%`), `64×26dp` regular sparkline | Row (`46.5dp`): Line 1 = Ticker (`14sp` Bold), Line 2 replaces company name during active extended session with **`☾ Overnight 138.07 -0.53%`** (`10sp` SemiBold `tnum`; `☾ Night` on `W3 < 290dp`; `☀ Pre` / `◐ Post` for pre/post) | Line 2 stays normal Company Name (`Interactive Brokers Group, Inc.`) | Fixed bottom caption bar (`16dp`, `0.5dp` top rule): **`Close · Fri Dec 4`** (left) · **`☾ Mon Dec 7 trading day`** (right; `W3`: `☾ Mon Dec 7 day`) |
| **`2×4` Widget** (`336×162dp`, **3 visible rows**) | *(No top header — matches iOS Medium)* | Official regular close (`669.37`), regular `%` capsule (`-1.49%`), `64×24dp` regular sparkline | Row (`42.5dp`): Line 1 = Ticker (`14sp` Bold), Line 2 replaces company name during active extended session with **`☾ Overnight 668.42 -0.14%`** (`10sp` SemiBold `tnum`; `☾ Night` on `W3`) | Line 2 stays normal Company Name | Fixed bottom caption bar (`17dp`, `0.5dp` top rule): **`☾ Mon Dec 7 day · Close · Fri Dec 4`** (left; `W3`: `☾ Dec 7 day · Close · Fri Dec 4`) · **`Sun 10:48 PM ↻`** (right) |
| **`2×2` Widget** (`168×162dp`, **3 visible rows**) | *(No top header — matches iOS Small)* | Official regular close (`669.37`), regular `%` capsule (`-1.49%`), `32×20dp` sparkline (hidden on `W1 < 155dp`) | Row (`42dp`): Ticker + inline `8.5dp` indigo `☾` tag (`VOO ☾`, `QQQ ☾`) over truncated company name (`10sp`) — too narrow for second price column | Ticker omits `☾` (`IBKR`) | Always-visible tooltip-free bottom caption bar (`18dp`, `0.5dp` top rule): **`☾ Overnight`** (left, `9.5sp` SemiBold indigo; `☾ Night` if wide date e.g. `Wed Sep 30`) · **`Close · Fri Dec 4`** (right, `9.5sp` Medium secondary; `W1 < 155dp`: `☾ Night` \| **`Fri Dec 4`**). Scrollable refresh row uses **`Sun 10:48 PM ↻`**. |

---

## 7. Time Formatting, Timezone & Mandatory `en-US` Locale Rules

### 7.1 Hard Rule: Consistent `en-US` (`Locale.US`) Everywhere
Every date, month name, weekday, AM/PM marker, and timezone abbreviation in the app and all home-screen widgets **MUST** use **`Locale.US` (`en-US`)** — **never** `Locale.getDefault()` or the Android system locale.
- **Large Stock List date**: Keep exact iOS Stocks typography (`type.displayDate`: `34sp` SemiBold, `color.text.secondary`), formatted strictly with `DateTimeFormatter.ofPattern("MMMM d", Locale.US)` → **`"December 6"`** (never `"十二月 6"` when device system language is `zh-CN`).
- **Widgets & session headers**: `"Dec 7"`, `"Close · Fri Dec 4"`, `"At close · Fri Dec 4"`, `"Mon Dec 7 trading day"`, `"Sun 10:48 PM EST"`, `"Sun 10:48 PM"`, `"9 PM"`, `"4 AM"` must all pass `Locale.US` explicitly.

### 7.2 US Market Timezone & Format Table
All US market-clock timestamps format in **US Eastern Time (`America/New_York`)** with **tabular numerals (`tnum`)** and **`Locale.US`**, never 24-hour military strings in prose headers:

| Context | Format Pattern (`Locale.US`) | Examples |
|---|---|---|
| **Large Stock List editorial date** | `MMMM d` *(device local date, strictly `Locale.US`)* | `December 6`, `January 18` *(never `"十二月 6"`)* |
| **Wall-clock timestamp (Detail & List strip)** | `EEE h:mm a z` *(weekday + 12-hour, no leading zero, `AM`/`PM`, `EST`/`EDT`)* | `Sun 10:48 PM EST`, `Mon 7:12 AM EST`, `Fri 7:59 PM EST` |
| **Wall-clock timestamp (Compact & Widgets)** | `EEE h:mm a` *(weekday + 12-hour)* | `Sun 10:48 PM`, `Mon 8:30 PM`, `Fri 7:59 PM` |
| **Official close date context (Detail)** | `At close · EEE MMM d` | `At close · Fri Dec 4`, `At close · Mon Dec 7` |
| **Unified regular-close widget label (`4×4`, `2×4`, `2×2` W2)** | `Close · EEE MMM d` *(W1 `< 155dp` `2×2` shortest form: `EEE MMM d`)* | `Close · Fri Dec 4` *(W1 `2×2`: `Fri Dec 4`; never `Close · Fri 4` or `Close · Dec 4`)* |
| **Key Statistics session label (Detail)** | `Regular session · EEE MMM d` | `Regular session · Fri Dec 4`, `Regular session · Mon Dec 7` |
| **Active extended trade-date + wall-clock pair** | `EEE MMM d trading day · EEE h:mm a z` *(compact: `EEE MMM d trading day · EEE h:mm a`)* | `Mon Dec 7 trading day · Sun 10:48 PM EST`, `Fri Dec 4 trading day · Fri 7:59 PM EST` |
| **Reopen label — same evening (`D_open == today`)** | `<Prefix> · <EEE MMM d> trading day starts 9:00 PM tonight` | `Paused · Tue Dec 8 trading day starts 9:00 PM tonight`, `Holiday · Tue Jan 19 trading day starts 9:00 PM tonight` |
| **Reopen label — later evening (`D_open > today`)** | `<Prefix> · <EEE MMM d> trading day starts Sun 9:00 PM` or `... starts <EEE MMM d>, 9:00 PM` | `Mon Dec 7 trading day starts Sun 9:00 PM`, `Holiday weekend · Tue Jan 19 trading day starts Mon Jan 18, 9:00 PM` |
| **Under-chart overnight feed freshness** | `Nasdaq last sale · through h:mm a` *(amber SemiBold if lag > 10 min)* | `Nasdaq last sale · through 9:02 PM` |
| **Schedule line (Detail)** | `Schedule: <Calendar> · <Venue>` | `Schedule: US 23/5 · Nasdaq`, `Schedule: US 23/5 · NYSE Arca` |
| **Early-close notice** | `Early close h:mm a` | `Early close 1:00 PM` |
| **Widget header trade date & clock (`4×4`)** | `MMM d` (trade date while active) + `EEE h:mm a` | `Dec 7` + `Sun 10:48 PM` |
| **`1D` Chart X-Axis ticks (US 23/5)** | `9 PM`, `4 AM`, `9:30`, `4 PM`, `8 PM` *(early close: `1 PM`, `5 PM`; compact `9p`/`4a`/`9:30`/`4p`/`8p` on `< 345dp`)* + `ET` under Y-axis | `9 PM`, `4 AM`, `9:30`, `4 PM`, `8 PM` |
| **OHLC strip right label (Selected / Latest Candle)** | Scrubbing candle: `Candle · h:mm a` / `Candle · MMM d` · Scrubbing overnight point: `Sale · h:mm a ET` · At rest (latest candle): `Candle · h:mm a` (`Candle · EEE h:mm a` on holiday/weekend) · 0 candles: `No candles · 1D` | `Candle · 7:45 PM`, `Candle · Fri 7:45 PM`, `No candles · 1D` |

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
