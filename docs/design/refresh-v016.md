# Refresh v0.1.6 — Widget-Only Interval & Foreground Real-Time Polling Specification

Authoritative architecture, research evaluation, UX specification, and polling state machine for **`info.zhuoyin.marketviewer`** v0.1.6. Separates **background widget scheduling** from **foreground live updates** so quotes feel instant while the app is open without wasting background battery or hitting Yahoo/Nasdaq rate limits.

Reference mockups (`1 CSS px = 1 dp`, `@2x` PNGs under `mockups/png/`):
- Settings Widget Refresh dropdown menu (EN Dark / Light): [settings-widget-interval-menu-dark.html](mockups/settings-widget-interval-menu-dark.html) · [settings-widget-interval-menu-light.html](mockups/settings-widget-interval-menu-light.html)
- Settings Widget Refresh dropdown menu (简体中文 Dark): [settings-widget-interval-menu-zh-dark.html](mockups/settings-widget-interval-menu-zh-dark.html)

---

## 1. Settings UI: Widget-Only Interval Dropdown

### 1.1 Why Collapse the 6-Row Radio Card into a Dropdown Row
In v0.1.1–v0.1.5, the 6-row `REFRESH INTERVAL` radio card controlled both foreground timers and widget schedules and consumed `~340dp` of Settings height. Now that **in-app quotes update live automatically**, the refresh interval applies **exclusively to home-screen widgets**. Collapsing it to a single iOS-style **picker / dropdown row** (`56dp` tall):
1. Clarifies that this setting affects widgets only, never in-app live streaming/polling.
2. Keeps `Settings` cleanly scannable on a single `393 × 852 dp` phone viewport even after adding the 3-row **Language / 语言** card.

### 1.2 Exact Row & Dropdown Menu Geometry (`dp` / `sp`)
- **Section Header**: `WIDGET REFRESH` (`en`) / `小组件刷新` (`zh-CN`), `12sp` SemiBold, `color.text.secondary`, `paddingStart = 12dp`, `paddingTop = 4dp`, `paddingBottom = 8dp`.
- **Trigger Row** (inside standard `14dp`-radius `color.bg.surface` card):
  - Height: `minHeight = 56dp`, `paddingHorizontal = 16dp`, full-row clickable.
  - Left label: **`Widget refresh interval`** (`en`) / **`小组件刷新频率`** (`zh-CN`), `16sp` Regular, `color.text.primary`, `weight(1f)`.
  - Right value + chevron: current selection label (e.g., `15 minutes` / `15 分钟`), `15sp` Regular, `color.text.secondary`, `6dp` gap, trailing up/down chevron pair (`14dp` tall, `1.6dp` stroke, `color.text.secondary`—classic iOS menu picker indicator).
  - TalkBack semantics: `Role.DropdownList`, `stateDescription = selectedLabel`.
- **Dropdown Menu (`DropdownMenu`)**:
  - Anchored right-aligned beneath the trigger row (`offset = DpOffset((-16).dp, 4.dp)`).
  - Width: **`248 dp`** (`minWidth = 228dp`), corner radius **`14 dp`**, container `color.edit.menuBg` (`#1C1C1E` D / `#FFFFFF` L), `0.5dp` `color.edit.menuBorder`, `elevation = 12dp`.
  - **6 Items** (`minHeight = 46dp` each, `paddingHorizontal = 14dp`, `0.5dp` dividers):

| Enum | `en` Label | `en` Trailing Hint | `zh-CN` Label | `zh-CN` Trailing Hint | Widget Scheduler |
|---|---|---|---|---|---|
| `Interval.One` | `1 minute` | `Active hours · 5m overnight` | `1 分钟` | `交易时段 · 夜盘 5 分钟` | `AlarmManager` (`setAndAllowWhileIdle`) |
| `Interval.Five` | `5 minutes` | `Active hours · 5m overnight` | `5 分钟` | `交易时段 · 夜盘 5 分钟` | `AlarmManager` (`setAndAllowWhileIdle`) |
| `Interval.Fifteen` *(Default)* | `15 minutes` | `Default` | `15 分钟` | `默认` | `WorkManager` periodic (`900_000 ms`) |
| `Interval.Thirty` | `30 minutes` | *(none)* | `30 分钟` | *(none)* | `WorkManager` periodic (`1_800_000 ms`) |
| `Interval.Hour` | `1 hour` | *(none)* | `1 小时` | *(none)* | `WorkManager` periodic (`3_600_000 ms`) |
| `Interval.Manual` | `Manual only` | `Tap widget to refresh` | `仅手动刷新` | `点击小组件刷新` | Cancelled (manual tap `↻` only) |

  - Selected item shows a leading/trailing `18dp` checkmark tinted `color.accent.interactive` (`#0A84FF` D / `#007AFF` L) and subtle selected tint (`color.accent.interactive` at `10%` alpha).
  - Item text layout: primary label (`15sp` Regular `color.text.primary`, `Medium` when selected) with optional compact secondary hint (`11.5sp` Regular `color.text.secondary`) stacked neatly below the label when present so items never collide horizontally in `248dp` width.
- **Section Footer** (`12sp` Regular, LH `16sp`, `color.text.secondary`, `paddingHorizontal = 12dp`, `paddingTop = 8dp`):
  - **en**: `"In-app quotes update live while open. This interval controls home-screen widgets only. 1- and 5-minute alarms follow trading hours (5 min overnight) and may be deferred by Android Doze."`
  - **zh-CN**: `"应用打开时行情将实时自动更新；此频率仅控制桌面小组件的后台刷新。1 分钟与 5 分钟闹钟仅在交易时段运行（夜盘为 5 分钟），并可能受 Android 省电模式延迟。"`

---

## 2. Research: Keyless Real-Time Streaming vs. Adaptive HTTP Polling

### 2.1 Candidate Sources Evaluated

| Source | Protocol / Endpoint | Keyless? | Real-Time Coverage | Feasibility & Maintenance Risk | Terms / Legal Risk |
|---|---|---|---|---|---|
| **Yahoo Finance WebSocket Streamer** | `wss://streamer.finance.yahoo.com/?version=2` (`{"subscribe":[...]}` → Base64 `quotefeeder.PricingData` Protobuf) | Yes (unofficial) | Regular, Pre-Market (`0`), Post-Market (`2`), Extended (`3`) price ticks. **Does NOT reliably deliver Blue Ocean ATS US 23/5 Overnight quotes** or OHLC candles / 52W stats / splits. | **Medium-High risk**: Undocumented `.proto` schema (`__finStreamer-proto.js`) can change without warning; requires Protobuf wire decoder; mobile Wi-Fi ↔ 5G handoffs cause silent socket stalls; persistent TLS radio wakeups drain battery faster than batched HTTP polls; heavy subscriptions or datacenter IPs trigger disconnects / IP bans. | Unofficial internal frontend endpoint; breaches Yahoo Terms of Service for automated scraping/redistribution ([Yahoo Terms](https://help.yahoo.com/kb/account/SLN2310.html)). |
| **Yahoo HTTP v7 Batch + v8 Chart** *(current stack)* | `query1/2.finance.yahoo.com/v7/finance/quote?symbols=…&overnightPrice=true` + `/v8/finance/chart/{symbol}` | Yes (cookie + crumb) | Full **Regular + Pre + Post + Blue Ocean Overnight** + official OHLC, 52W High/Low, volume, and split events (`?events=split`). | **High reliability**: Already built, battle-tested with `query2` failover, `SessionCookies` + `crumb` reuse, mutex serialization, and Google/Nasdaq fallbacks ([data-sources.md](../data-sources.md)). Single batch call fetches up to 50 tickers in `~150–300ms`. | Same personal-use keyless risk profile as existing app; zero new undocumented binary protocols. |
| **Nasdaq Public API** | `api.nasdaq.com/api/quote/{symbol}/info` & `/chart` | Yes (no WebSocket) | Overnight Global Trading Session last-sale prints & line series. | No public WebSocket exists; HTTP endpoints aggressively rate-limit high-frequency polling (`429` / Akamai WAF). Best kept as overnight fallback & 60s chart trace. | [Nasdaq Legal](https://www.nasdaq.com/legal) — public web frontend, no redistribution rights. |
| **Google Finance** | `www.google.com/finance/quote/{SYMBOL}:{EXCH}` | Yes (no WebSocket) | Regular & overnight fallback scraped from HTML `AF_initDataCallback`. | HTML payload is heavy (`> 200 KB`/symbol), brittle to DOM changes; suitable only as emergency fallback. | [Google Finance Disclaimer](https://www.google.com/intl/en/googlefinance/disclaimer/) — prohibits reprocessing/redistribution. |
| **Finnhub / Polygon / Alpaca / TwelveData** | Official WebSocket / REST | **No** (API key required) | Real-time IEX / SIP / crypto streams | High stability, but violates `market_viewer`'s strict **zero-API-key, zero-account** product design. | Commercial / personal key tiers. |

### 2.2 Technical Evidence on `wss://streamer.finance.yahoo.com`
Community reverse-engineering (e.g., [yfinance / yahoolive / Go `quotefeeder.PricingData`](https://pkg.go.dev/github.com/piquette/finance-go) and [PricingData Protobuf analyses](https://jonpalmisc.com/posts/yahoo-finance-websocket/)) confirms:
- Connecting to `wss://streamer.finance.yahoo.com` and sending `{"subscribe":["NVDA","VOO"]}` returns Base64-encoded `PricingData` messages containing `id`, `price`, `time`, `marketHours` (`PRE_MARKET=0`, `REGULAR_MARKET=1`, `POST_MARKET=2`, `EXTENDED_HOURS_MARKET=3`), `change`, `changePercent`, and `dayVolume`.
- However, `PricingData` emits **tick deltas only**—it omits `overnightMarketPrice` (Blue Ocean ATS), omits `52W High/Low`, omits intraday `5m` OHLC bars, and requires a separate HTTP bootstrap anyway. On Android mobile networks, maintaining a long-lived WebSocket with heartbeat/reconnect logic plus HTTP fallback adds complexity with marginal latency gain over a 10-second batched HTTP poll for a watchlist/chart viewer (not an order-execution terminal).

### 2.3 Recommendation: **Adaptive Batched HTTP Polling** (Ship in v0.1.6)
**Use adaptive batched HTTP polling over the existing keyless pipeline (`Yahoo v7 batch + v8 chart + Nasdaq overnight + Google fallback`)**—do **not** ship `wss://streamer.finance.yahoo.com` in v0.1.6.
- **Why**: One single `v7/finance/quote` batch request every **10 seconds** during Regular hours (`6 req/min` total for the entire watchlist!) delivers near-real-time quotes across **all** sessions (including Blue Ocean Overnight), stays far below Yahoo's `429` throttling thresholds, reuses the existing cookie/crumb session, requires zero Protobuf dependencies, handles Wi-Fi ↔ 5G switches cleanly, and drops to `0 req/min` when markets are closed or the app is backgrounded.

---

## 3. Foreground Real-Time Polling Specification

### 3.1 Cadence by Resolved Market Session

Foreground polling is **completely decoupled** from `settings.interval` (even when Widget Refresh is set to `1 hour` or `Manual only`, the open foreground app still polls live!).

| Resolved Session (`MarketSchedule.session`) | Batch Quote Cadence (`v7/finance/quote`) | Active Detail `1D` Chart Reconcile (`v8/chart` or Nasdaq) | Watchlist Sparkline Sync (`v8/chart`) | Notes |
|---|---|---|---|---|
| **`REGULAR`** (`9:30 AM – 4:00 PM ET`, or `1:00 PM` early) | **10 seconds** | **60 seconds** *(live last candle updated every 10s from quote)* | **5 minutes** *(append live price to cached `closes` between syncs)* | Peak liquidity; 6 batch requests/min |
| **`PRE_MARKET`** (`4:00 – 9:30 AM ET`) | **15 seconds** | **120 seconds** *(live pre-market candle updated every 15s)* | **None** *(regular sparkline unchanged until 9:30 AM)* | Thinner volume; saves quota |
| **`AFTER_HOURS`** (`4:00 – 8:00 PM ET`, or `1:00–5:00 PM` early) | **15 seconds** | **120 seconds** *(live post-market candle updated every 15s)* | **None** *(regular close locked at 4:00 PM)* | Captures earnings reactions cleanly |
| **`OVERNIGHT`** (`9:00 PM D-1 – 3:55/4:00 AM D` ET) | **30 seconds** *(Yahoo v7 `overnightPrice=true`; Nasdaq/Google fallback capped at `>= 60s`)* | **60 seconds** *(Nasdaq `lastSales` chart trace; respects `chartRetryAfter`)* | **None** *(reuses regular sparklines)* | Protects `api.nasdaq.com` from WAF throttling |
| **`CRYPTO` (`24/7`)** | **15 seconds** *(crypto symbols only)* | **60 seconds** | **5 minutes** | Keeps `BTC-USD` live on US weekends/holidays without polling closed US stocks |
| **`PAUSED`** (`8:00 – 9:00 PM ET` Mon–Thu) | **Idle** after 1 settlement fetch at `8:02 PM ET` | **Idle** until `9:00 PM ET` rollover | **Idle** | Wakes automatically at `9:00 PM ET` |
| **`CLOSED_WEEKEND` / `CLOSED_HOLIDAY`** | **Idle** *(1 catch-up fetch on app launch if `snapshot.attempted < lastClose + 120s`)* | **Idle** | **Idle** | Zero wasted calls when markets are closed |

#### Mixed-Watchlist Rule
- Partition watchlist symbols (plus any currently opened non-watchlist Detail ticker) into `activeSymbols` (`schedule.session.active == true`) and `closedSymbols`.
- Each poll tick requests **only `activeSymbols`** (plus any `closedSymbols` whose cached quote has `fetched < window.close + 120_000` so they settle once after close).
- Loop sleep duration = `min(cadence(s) for s in activeSymbols)`. If `activeSymbols` is empty, schedule a single coroutine delay until `min(nextOpen)` (or `8:02 PM` settlement).

### 3.2 Batching & Visible Detail Ticker Priority
1. **Single Batch Request**: Fold all due `activeSymbols` **plus** the currently visible Stock Detail ticker (if opened from Search and not in the watchlist) into **one** `GET /v7/finance/quote?symbols=SYM1,SYM2,…&overnightPrice=true` call (chunked at 50 symbols max).
2. **Visible Detail Priority**:
   - The visible Detail symbol (Single-Pane Detail OR Two-Pane right pane) is always included at index 0 of the batch and receives immediate UI state emission before background sparkline updates.
   - If the user taps a new ticker while a background sparkline batch is running, cancel/defer non-visible sparkline fetches and prioritize the newly opened ticker's `history()` + `sessionQuotes()` call.
3. **Business News Decoupling**: Foreground quote ticks **never** refetch Business News every 10s. Refresh news only on cold launch (if `> 15 min` old), when the user opens the News sheet (if `> 15 min` old), or on explicit pull-to-refresh / `Refresh Now`.

### 3.3 `1D` Chart Live Append & Merge Rules
Between 60–120s full `/v8/finance/chart` reconciliations, the active `1D` candlestick chart stays seamlessly alive using the 10–15s quote batch with **zero extra chart HTTP requests**:

1. **Eligible sessions**: `REGULAR`, `PRE_MARKET`, `AFTER_HOURS` (when `range == ChartRange.Day` and `bars.isNotEmpty()`).
2. **Extract live tick `(tickPrice, tickTime)`**:
   - In `REGULAR`: `quote.price` and `quote.marketTime`.
   - In `PRE_MARKET` / `AFTER_HOURS`: `activePrint.price` and `activePrint.time` (only if `schedule.accepts(tickTime, schedule.session)`).
   - Reject if `tickPrice <= 0`, `tickTime == null`, or `tickTime < lastBar.time`.
3. **Bucket alignment**:
   - Determine active bar duration `bucketSec = if (history.interval == "15m") 900L else 300L`.
   - `bucketStart = (tickTime / bucketSec) * bucketSec`.
   - **Never cross a session boundary** (`pre → regular` at `9:30 AM` or `regular → post` at `4:00 PM`) or trade-date boundary.
4. **Merge or Append**:
   - **Same bucket (`bucketStart == lastBar.time`)**: Replace `lastBar` in memory with:
     ```kotlin
     lastBar.copy(
         high = maxOf(lastBar.high, tickPrice),
         low = minOf(lastBar.low, tickPrice),
         close = tickPrice,
     )
     ```
     *(Never alter `open`, and never fabricate synthetic volume deltas.)*
   - **New bucket (`bucketStart > lastBar.time`)**: Append `Candle(bucketStart, open = tickPrice, high = tickPrice, low = tickPrice, close = tickPrice, volume = 0L)`.
5. **Reconciliation**: Every `60s` (`REGULAR`) or `120s` (`PRE`/`POST`), fetch full `/v8/finance/chart?range=1d&interval=5m&includePrePost=true` and replace the in-memory bars cleanly (filling real per-bar volume and any intra-bar wicks missed between 10s snapshots). Re-apply the latest quote tick if the quote's `marketTime` is newer than the chart's last bar.
6. **Overnight (`OVERNIGHT`)**: Never synthesize OHLC candles from Blue Ocean quote ticks. Keep the Detail header quote live every `30s` and refresh the Nasdaq `lastSales` trace every `60s` (honoring `bestSeries()` and the `> 10 min` amber stale indicator).
7. **Multi-Day Ranges (`1W` / `1M` / `3M` / `1Y` / `5Y`)**: Never poll `/v8/finance/chart` on the 10s timer; keep the Detail hero price live from the quote batch and refetch multi-day history only on manual pull-to-refresh or trade-date change.

### 3.4 Error / `429` Backoff & Cookie/Crumb Reuse
- **Session Reuse**: Keep the single in-memory `SessionCookies` + `crumb` inside `YahooSession` across all foreground polls. Never call `fc.yahoo.com` or `getcrumb` unless cookies expired or Yahoo returned `401`/`429`.
- **Exponential Backoff with Jitter (`±15%`)**:
  - Track `consecutiveFailures` on the foreground poll loop:
    - `0` failures → `baseCadence` (`10s` / `15s` / `30s`)
    - `1` failure → `30s`
    - `2` failures → `60s`
    - `3` failures → `120s`
    - `>= 4` failures → **`300s` (5-minute cap)**
  - Add `±15%` random jitter to each retry delay so clients never hammer endpoints in lockstep.
- **HTTP `429` / `401` Handling**:
  - Honor `YahooSession`'s existing `Retry-After` header and `>= 5 min` shared cooldown (`nextAttempt`).
  - While `YahooSession` is in cooldown, pause Yahoo polling until `nextAttempt` and allow optional Google/Nasdaq fallback at **`>= 60s`** cadence for active symbols only.
  - Reset `consecutiveFailures = 0` immediately upon the first successful HTTP 200 response or an explicit user pull-to-refresh.

### 3.5 Lifecycle, Overlay Pause & Widget Isolation
- **Foreground Lifecycle (`Lifecycle.State.STARTED`)**:
  - Run the foreground poll loop strictly inside `lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED)` in `MainActivity`.
  - When the user presses Home, switches apps, or turns the screen off (`ON_STOP`), the coroutine cancels immediately—**0 network calls in the background**.
  - On return (`ON_START`), if `now - lastQuotePoll >= baseCadence` and any symbol is active, fire an immediate catch-up batch fetch (with `>= 3s` debounce to avoid rapid-toggle storms).
- **Modal Overlay Throttling (Updated in v0.1.8 — see [round7-v018.md](round7-v018.md) §4)**:
  - **Keep foreground polling active while `Edit Watchlist` is open**: `Edit Watchlist` is an in-place mode on `Stocks` (and in Two-Pane keeps the right-hand `StockDetail` live and visible). Never pause foreground polling or flash `"Delayed · Retrying"` / `"行情延迟 · 重试中"` merely because `Edit Watchlist` was open.
  - Pause the 10–15s foreground poll loop **only** while full modal overlays that completely leave the market screen (`Settings`, `News`, or `Search` without an opened `searchDetail`) are open; resume with an immediate catch-up fetch on close without falsely displaying `"Delayed · Retrying"`.
- **Strict Widget Isolation**:
  - Foreground live polling **NEVER** calls `WidgetRefresh.configure()`, never cancels or resets `WorkManager` (`widget-periodic`), and never reschedules `AlarmManager` (`widget-short`).
  - `WidgetRefresh` and `QuoteWorker` read `settings.interval` exclusively.
  - **Widget Redraw Throttle**: While the app is in the foreground, do **not** call `StockWidget.updateAll()` on every 10-second quote tick (that wakes the launcher Binder IPC continuously). Instead, batch-sync widget displays at most once every **60 seconds** while foregrounded, plus once cleanly on **`ON_STOP`** (leaving the app) and immediately on structural edits (reorder, add/remove ticker, theme, color inversion, language change).

---

## 4. Subtle "Live" Freshness Indicator Design

### 4.1 Design Rationale (Spec'd — Minimal, Honest, Zero Clutter)
With automatic 10–30s foreground updates, users need a quiet signal that prices are updating live without needing to pull-to-refresh—**and** an honest signal when markets are closed or rate-limited. Loud pulsing pills or red `"LIVE"` broadcast badges violate the calm iOS Stocks minimalism; a tiny `5dp` dot paired with tabular seconds (`tnum`) gives instant confidence with zero visual noise.

### 4.2 Visual & Copy Matrix

| State | Condition | Indicator Dot | `en` Copy | `zh-CN` Copy |
|---|---|---|---|---|
| **Live (Active & Fresh)** | `anyActiveSession && failures == 0 && age <= 2 × cadence` | `5dp` circle, `color.market.green.stroke` (`#30D158` D / `#248A3D` L), **static `alpha = 1.0f`** *(v0.1.8 — zero infinite animation; optional bounded `360ms` one-shot `1.0 → 0.55 → 1.0` pulse strictly when displayed quote data changes, never on no-op ticks)* | **`Live · Updated 9:41:05 PM`** | **`实时 · 更新于 21:41:05`** |
| **Updating** | Poll in flight > `1200ms` (rare; don't flash on fast `200ms` polls) | Same `5dp` dot (static) | `Updating…` | `更新中…` |
| **Delayed / Backoff** | `consecutiveFailures >= 1` or `YahooSession` cooldown during active session | `5dp` circle, `color.chart.staleDot` (`#FFB340` D / `#8A5A00` L), static | **`Delayed · Retrying`** | **`行情延迟 · 重试中`** |
| **Market Closed** | `PAUSED`, `CLOSED_WEEKEND`, or `CLOSED_HOLIDAY` (no active symbols) | **No dot** (never imply live streaming when closed) | **`As of Fri 8:00 PM EST`** | **`截至 周五 20:00 美东时间`** |

### 4.3 Placement (`dp` / `sp`)
- **Stock List**:
  - During `REGULAR` (when no 23/5 session strip is shown): single quiet `16dp` line directly under the editorial date (`marginTop = 2dp`, `11sp` Medium `tnum`, `color.text.secondary`) showing `[●] Live · Updated 9:41:05 PM` (or `实时 · 更新于 21:41:05`).
  - During extended hours (`OVERNIGHT` / `PRE` / `AFTER`): append compact `● 21:41:05` (or `● 9:41:05 PM`) on Line 2 right-aligned opposite `Capsules: Close · Fri Dec 4`—costs **`0 dp`** of additional header height!
- **Stock Detail**:
  - Replace `"Yahoo Finance · Pull to refresh"` in the bottom attribution line with:
    - Active session: **`● Live · Updated 9:41:05 PM · Yahoo Finance`** (`● 实时 · 更新于 21:41:05 · Yahoo Finance`)
    - Closed market: **`As of Fri 8:00 PM EST · Yahoo Finance · Pull to refresh`** (`截至 周五 20:00 美东时间 · Yahoo Finance · 下拉刷新`)
  - Costs **`0 dp`** of above-the-fold vertical budget (preserves Round 4b layout untouched).
- **Widgets**: Never show a pulsing `"Live"` dot on home-screen widgets (widgets are scheduled snapshots, not live streams; they keep their existing `Sun 10:48 PM ↻` timestamp).

---

## 5. Incremental Updates

Foreground ticks must update live prices with minimal network traffic and minimal state churn. They must still rescale and redraw whenever a sharp move would clip or distort the chart.

### 5.1 Default Tick: Fetch Live Quote Batch Only & Merge in Place
1. **Network payload**: On every foreground tick (`10s` Regular, `15s` Pre/Post/Crypto, `30s` Overnight), fetch **only** the live quote batch (`GET /v7/finance/quote?symbols=…&overnightPrice=true`). Fetch the active Detail ticker's latest chart point or Nasdaq `lastSales` trace only when due on its slower cadence.
2. **Do not refetch static or bulk fields on routine ticks**: Never refetch full chart history (`1D` or `1W`–`5Y`) on the quote timer. Do not refetch static Key Statistics (`52W High`, `52W Low`, `Previous Close` within the same trade date, `Exchange`, `Currency`, `Company Name`, `Schedule`), split events (`?events=split`), or Business News.
3. **In-place snapshot merge**: Merge only live fields from the batch response into the already-loaded `Quote` and `DetailSnapshot`:
   - Regular session fields: `regularMarketPrice`, `regularMarketChange`, `regularMarketChangePercent`, `regularMarketTime`, and active intraday `regularMarketDayHigh`, `regularMarketDayLow`, `regularMarketVolume`.
   - Extended / Overnight session fields: active extended `price`, `change`, `changePercent`, `time`, and `source`.
   - Preserve all loaded static metadata, `52W` bounds, cached `1D`/`1W`–`5Y` bars, and watchlist sparkline history untouched.

### 5.2 Scoped UI Updates (No Full Rebuilds or Remounts)
Routine foreground ticks update **only** the affected leaf values:
- **Watchlist row**: Live price, delta/capsule, sparkline tail (active `REGULAR`/`CRYPTO` only), and held-position micro-row (`Day P&L` / `Total P&L`). Key `LazyColumn` items by `symbol` and read per-symbol state so unchanged rows do not recompose.
- **Stock Detail header**: Hero price and delta (or extended-hours/overnight price, delta, and wall-clock timestamp). Update `Day High`, `Day Low`, or `Volume` rows in `KEY STATISTICS` only if those values changed.
- **Stock Detail `1D` chart**: Latest candle (via §3.3 in-memory merge/append) or latest overnight last-sale point, plus the resting OHLC readout strip.
- **Stock Detail `MY POSITION` card**: Recomputed `Market Value`, `Day P&L`, and `Total P&L` derived locally from the merged mark price and cached `Position`.
- **Freshness line**: Timestamp copy (`Live · Updated 9:41:05 PM` / `实时 · 更新于 21:41:05`).

**Hard prohibitions on a routine tick**:
- Never rebuild or replace the watchlist collection or reset list scroll position.
- Never remount Stock Detail, show the cold-cache loading skeleton (§2.4.2 of [detail.md](detail.md)), clear scrub selection, or reset the active range chip.
- Never recompute or redraw the entire chart path, gridlines, or axis labels when the incoming point fits inside the current scale. Cache static historical paths in `drawWithCache` (or a remembered viewport keyed on `(seriesVersion, yMin, yMax, xDomain)`). Paint only the updated last candle or last-sale point on top.

### 5.3 Unchanged Quote → No-Op (No State Emit)
Before emitting UI state for a ticker, compare the incoming merged live fields against the currently held snapshot:
- Equality tuple: `(regularPrice, regularChange, regularChangePercent, regularMarketTime, activeSession, extendedPrice, extendedChange, extendedChangePercent, extendedTime, dayHigh, dayLow, volume)`.
- If all shown values match the cached snapshot and the quote timestamp has not advanced, treat the ticker as a **no-op**. Skip snapshot mutation, `1D` candle or sparkline edits, and position P&L recomputation. Emit **no** new state for that ticker.
- If every ticker in the batch matches its cache, update only the internal poll clock for backoff and freshness tracking. Emit no new watchlist or detail state.

### 5.4 When Rescale & Redraw Is Mandatory (Never Clip or Mis-Scale)
Skipping full redraws is strictly an in-scale optimization. **Never skip a redraw when a new point would clip, press flat against an edge, or mislead the reader.**

Let the rendered chart viewport have Y-axis bounds `[yMin, yMax]` matching the top and bottom axis labels, with span `ySpan = max(yMax - yMin, 1e-6)`. These bounds already include `8dp` vertical padding around `[dataMin, dataMax]`. Let `paddedRange = [paddedMin, paddedMax]` denote the padded visible price range.

**Rescale & redraw trigger** — recompute axes and redraw the full visible path, gridlines, Y-axis labels, and Previous-Close baseline whenever **any** condition holds:
1. **Axis / clipping breach**: `newHigh > yMax` or `newLow < yMin` (the new wick or last-sale point would clip outside the plotted axis labels).
2. **Padded-range breakout (`≥ 1%`)**: `newHigh` exceeds `paddedMax` by `≥ 1%` of `ySpan`, or `newLow` falls below `paddedMin` by `≥ 1%` of `ySpan`. Equivalently, trigger whenever `newHigh >= yMax - 0.01 * ySpan` or `newLow <= yMin + 0.01 * ySpan` so a spike never crowds the edge.
3. **X-axis / session boundary shift**: A new bucket extends the active X-axis domain, crosses a session boundary (`PRE → REGULAR`, `REGULAR → POST`), or rolls over `tradeDate`.
4. **Watchlist sparkline breach**: For an individual watchlist row during `REGULAR`/`CRYPTO`, `newPrice > sparkMax` or `newPrice < sparkMin` rescales and redraws **only that row's** sparkline.

### 5.5 Incremental Update Decision Matrix

| Incoming Tick Case | Exact Condition | Required Action |
|---|---|---|
| **Unchanged** | All shown live fields and timestamps match the cached snapshot | **No-op** — skip merge, skip P&L recompute, emit **no** UI state, perform **0** canvas redraws |
| **Small in-scale move** | Quote changed, AND `newLow > yMin + 0.01 · ySpan` and `newHigh < yMax - 0.01 · ySpan` within the current X-axis domain | **Last-point merge** — merge quote and update affected text/P&L. Update only the last `1D` candle or point (or sparkline tail). Keep existing axes, gridlines, and historical path untouched. |
| **Out-of-scale move** | `newHigh > yMax`, `newLow < yMin`, new high/low exceeds the padded visible range by `≥ 1%`, or X-axis/session domain changes | **Rescale & redraw** — recompute axes, labels, gridlines, and Previous-Close line. Redraw the visible path for that chart without refetching full history or remounting Detail. |

### 5.6 Full History Refetch Cadence (Unchanged)
Full chart history reconciliation stays on the slower cadences defined in §3.1 and §3.3, never on every 10–30s quote tick:
- **Active Detail `1D` chart**: Full `/v8/finance/chart` every **60s** (`REGULAR` / `CRYPTO`) or **120s** (`PRE_MARKET` / `AFTER_HOURS`), and Nasdaq `lastSales` trace every **60s** (`OVERNIGHT`).
- **Watchlist sparklines**: Full `/v8/finance/chart` sync every **5 minutes** (`REGULAR` / `CRYPTO` only). Reuse unchanged in `PRE_MARKET`, `AFTER_HOURS`, and `OVERNIGHT`.
- **Multi-day ranges (`1W`–`5Y`) & static metadata**: Refetch only on initial load, range selection, trade-date rollover, or explicit user pull-to-refresh / `Refresh Now`.
