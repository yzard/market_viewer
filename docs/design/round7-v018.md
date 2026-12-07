# Round 7 Design Specification & Conformance Checklist — `market_viewer` v0.1.8

Master UX, state-machine, bilingual copy (`en-US` & `zh-CN`), idle-redraw, and keyboard-ergonomics specification for **`info.zhuoyin.marketviewer` v0.1.8** (targeting tip `db9f02a` / `0.1.7`), addressing six issues observed during physical Galaxy Z Fold 8 testing of `0.1.6` / `0.1.7`.

Related authoritative docs updated in this round:
- Idle-redraw & Edit Watchlist polling rules: [refresh-v016.md](refresh-v016.md) · [docs/refresh.md](../refresh.md)
- Overnight → Pre-Market handoff state machine & `"trading day"` unification: [sessions.md](sessions.md) · [docs/market-schedule.md](../market-schedule.md) · [widgets.md](widgets.md)
- Chinese timezone labels (`美东时间` / `美东`) & bilingual string keys: [language.md](language.md)
- Position form landscape keyboard & sticky Save: [positions.md](positions.md)

Reference mockups (`1 CSS px = 1 dp`, `@2x` PNGs `< 300 KB` under `mockups/png/`):
- Stock List — Nasdaq `3:55–4:00 AM` Handoff (EN Dark / Light): [list-handoff-nasdaq-dark.html](mockups/list-handoff-nasdaq-dark.html) · [list-handoff-nasdaq-light.html](mockups/list-handoff-nasdaq-light.html)
- Stock Detail — Pre-Market Waiting + `美东时间` Header (简体中文 Dark / Light): [detail-waiting-pre-zh-dark.html](mockups/detail-waiting-pre-zh-dark.html) · [detail-waiting-pre-zh-light.html](mockups/detail-waiting-pre-zh-light.html)

---

## 1. Idle Redraw, Battery & Automation-Friendly Motion (P0)

### 1.1 Confirmed Code Root Causes (Audited at `db9f02a`)
Physical Z Fold 8 profiling observed ~50 fps continuous painting and 35–55% CPU while idle with unchanged quotes, which also prevented Android UIAutomator / screen-reading automation from reaching an idle frame. Source audit confirms:

1. **Primary steady-state culprit — `StockList.kt:294–298` (`LiveStatus`)**:
   - `LiveStatus` runs `rememberInfiniteTransition(label = "Live").animateFloat(1f, .4f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "Freshness")` continuously whenever `market.session.active && !delayed && !status.updating && ValueAnimator.areAnimatorsEnabled()`.
   - `LiveStatus` is mounted on **both** `StockList` (header) and `StockDetail` (bottom attribution footer — visible continuously in Two-Pane on Fold 8).
   - In `StockList.kt:54–60` & `176–178`, `PullToRefreshBox` wraps the `LazyColumn` in `drawWithContent { layer.record { drawContent() }; drawLayer(layer) }` to feed the `24.dp` RenderEffect blur on the bottom Business News dock. Every 16 ms vsync tick of the `5dp` dot invalidates `StockList`, re-records the full list `GraphicsLayer`, and re-runs the `24dp` GPU blur continuously at ~50–60 fps.
2. **Transient-only infinite transitions (verify strict scoping)**:
   - `ChartSkeleton.kt:21–24`: `rememberInfiniteTransition(label = "Chart skeleton")` — allowed **only** while `loading && initialHistory && request == 0`; must leave composition immediately once chart data, error, or empty notice renders (never retained at `alpha = 0f`).
   - `StockList.kt:266–267` (`LoadingBar`): `rememberInfiniteTransition(label = "Loading")` — allowed **only** while `busy && quote == null && state.snapshot.attempted == 0L`; must leave composition once initial quotes resolve or fail.
3. **Confirmed clean — `SessionDisplay.kt:20–29` (`displayClock()`)**:
   - Delays to the next minute boundary (`delay(60_000 - clock.millis().mod(60_000L))`). **Keep once-per-minute; never convert to per-second.**

### 1.2 UX Decision: Replace Continuous Live Pulse with Static Fresh Dot
Supersedes `refresh-v016.md` §4.2's continuous `2400ms` (`1200ms` half-cycle) opacity breath:

- **Steady-State Live Dot (Required Default)**:
  - Render the `5dp` green circle (`color.market.green.stroke`: `#30D158` Dark / `#248A3D` Light) **completely static at `alpha = 1.0f`**.
  - **Zero `rememberInfiniteTransition` or repeating animation** in `LiveStatus`.
  - Keep all other `LiveStatus` dot rules unchanged: static amber (`Session.PAUSED.tint(p)`) for `Delayed · Retrying` / `行情延迟 · 重试中`, static green for `Updating…` / `更新中…`, and **no dot** when `!market.session.active` (`As of …` / `截至 …`).
- **Acceptable Optional One-Shot Feedback**:
  - If Codex wants subtle tactile confirmation when a real market trade moves a price, a **single bounded one-shot pulse** (`Animatable`, `1.0f → 0.55f → 1.0f`, total duration **`360ms`**, `FastOutSlowInEasing`, non-repeating) is permitted **strictly when displayed quote data actually changes** (never on unchanged no-op polls, and skipped whenever `!ValueAnimator.areAnimatorsEnabled()`).
  - A pure static dot with zero animation on ticks is equally compliant and preferred for maximum battery savings and deterministic UI-test settling.

### 1.3 Formal Idle-Redraw & Motion Invariant
1. **Zero infinite animations at rest**: No `rememberInfiniteTransition`, `infiniteRepeatable`, unbounded `withFrameMillis` loop, or repeating animation may remain active on `StockList`, `StockDetail`, `EditWatchlist` (when `picked == null`), `Search`, `Settings`, or `News` once data is on screen.
2. **Unchanged tick = zero redraw**: When a foreground poll tick returns quotes identical to the cached snapshot (no-op per `refresh-v016.md` §5.3) and no transient loading UI or user gesture is active:
   - Watchlist rows, sparklines, `1D` chart canvas, `MY POSITION` P&L, and the frosted News dock `GraphicsLayer` **must not** recompose or redraw continuously (target idle draw rate: **`0 fps`** between discrete minute clock ticks or real quote updates).
   - Scope `pollStatus` reads tightly to `LiveStatus` (do not hoist `pollStatus` into `StockList`'s outer `PullToRefreshBox` or `LazyColumn` scope) and avoid invalidating the full `StockList` blurred `GraphicsLayer` when nothing visible changed.
3. **Transient loading animations**: `ChartSkeleton`, `LoadingBar`, `LinearProgressIndicator` (range switch), and `PullToRefreshBox` spinner run **only** while their loading flag is `true` and must unmount immediately when done or failed. All fall back to static shapes when `!ValueAnimator.areAnimatorsEnabled()`.
4. **Acceptable bounded one-shot transitions (`<= 400ms`)**:
   - Cold-cache chart fade-in (`160ms`, `StockDetail.kt`)
   - Range crossfade (`150ms`, `StockDetail.kt`)
   - Edit Watchlist reorder placement (`180ms`, `EditWatchlist.kt`)
   - Optional one-shot `LiveStatus` confirmation pulse (`360ms`, only on actual displayed quote change)

---

## 2. Overnight → Pre-Market Handoff State Machine (`3:55–4:00+ AM ET`)

### 2.1 Observed Failure & Root Cause (`0.1.6` / `0.1.7`)
Live Fold 8 testing at `3:58–4:00 AM ET` saw `NVDA` alternate every refresh between its last overnight print (`137.02 @ 3:54`) and `"暂无夜盘成交"`, while every Nasdaq watchlist row's `18dp` overnight sub-line appeared and disappeared (`74dp ↔ 68dp` list jump). At `4:00:03 AM`, Detail showed `"盘前 等待报价"`; the first real pre-market print arrived at `4:00:36 AM`.

**Root causes in code**:
1. For Nasdaq listings, `window.overnightEnd = 3:55 AM` and `window.pre = 4:00 AM`, while `marketSchedule` keeps `Session.OVERNIGHT` until `4:00 AM` (`MarketSchedule.kt:171, 223`). Between `3:55` and `4:00 AM`, `schedule.accepts(stamp, OVERNIGHT)` rejects any print timestamped `>= 3:55 AM` (e.g. a Blue Ocean ATS print from Yahoo v7) as `null`.
2. `ForegroundQuotes.kt:26–27` (`mergeQuote`) overwrites `old.print` with `null` whenever `incoming.print == null`, discarding the valid `3:54 AM` print!
3. `Yahoo.kt:172–179` (`sessionQuotes`) alternately returns `regularCache` (with retained `3:54` print during the 60s fallback throttle) and fresh `batchQuotes` (with `print = null`), causing row-by-row flickering on every 30s tick.

### 2.2 Selected Strategy & Justification
- **Nasdaq `3:55–4:00 AM` handoff (`H2`)**: **Hold last valid overnight print (`< 3:55 AM`) — SELECTED.**
  - *Why over a separate waiting state*: (1) Prevents 9 of 11 default watchlist rows from collapsing `74dp → 68dp` for 5 minutes and hiding where overnight finished (`137.02`) right before pre-market opens; (2) matches the existing `Session.OVERNIGHT` schedule label honestly (Detail metadata still shows the real time, and the `DayChart` trace stops cleanly at `<= 3:55 AM`); (3) completely eliminates flicker across provider quirks (Blue Ocean `3:56 AM` prints or transient `null` responses).
- **Arca `3:55–4:00 AM` (`VOO`, NYSE/Arca listings)**: Arca's `overnightEnd` is **`4:00 AM`**, so Arca remains in active `OVERNIGHT` (`H1`) — continuing to accept live prints through `3:59:59 AM` and holding its last valid overnight print idempotently on any transient `null`.
- **At/after `4:00:00 AM` until first `PRE_MARKET` print (`H3`)**: Transition deterministically for **all** US 23/5 tickers to **one stable waiting-for-pre-market state** across List, Detail, and Widgets — keeping `74dp` Watchlist row height steady (zero list jump!) and never alternating back to `OVERNIGHT` or `"No overnight trades yet"` / `"暂无夜盘成交"`.
- **Once first `PRE_MARKET` print arrives (`H4`)**: Display live Pre-Market price and delta across all surfaces as today, retaining it monotonically within `PRE_MARKET`.

### 2.3 Four-State Handoff Machine (`H1 → H2 → H3 → H4`)

Transitions are strictly **monotonic forward** within trade date `D` (`H1 → H2 → H3 → H4`, never reversing).

| State | Window (ET) & Venue | `schedule.session` | Print Acceptance & Retention Rule |
|---|---|---|---|
| **`H1` Active Overnight** | `9:00 PM D-1 <= now < 3:55 AM D` (Nasdaq)<br>`9:00 PM D-1 <= now < 4:00 AM D` (Arca) | `OVERNIGHT` | Accept `OVERNIGHT` prints with `window.start <= stamp < window.overnightEnd && stamp <= now`. **Monotonic retention**: once a valid print is held, never replace it with `null` or an older timestamp on subsequent polls. |
| **`H2` Nasdaq Handoff** | `3:55:00 AM D <= now < 4:00:00 AM D` (Nasdaq listings only; Arca stays in `H1`) | `OVERNIGHT` | Reject *new* prints with `stamp >= 3:55 AM` (`window.overnightEnd`), **AND keep holding the last accepted `< 3:55 AM` `OVERNIGHT` print idempotently** across every poll and DataStore read until `4:00:00 AM`. Only show no-overnight state if zero prints existed in `[9:00 PM, 3:55 AM)`. |
| **`H3` Pre-Market Waiting** | `4:00:00 AM D <= now < 9:30:00 AM D`, **before** first accepted `PRE_MARKET` print (`stamp >= 4:00:00 AM`) | `PRE_MARKET` | Do **not** revert to `OVERNIGHT` print and do **not** show `"No overnight trades yet"`. Render the single stable waiting-for-pre-market UI below until a valid `PRE_MARKET` print arrives (`stamp in window.pre until window.regular && stamp <= now`). |
| **`H4` Active Pre-Market** | `4:00:00 AM D <= now < 9:30:00 AM D`, **after** first accepted `PRE_MARKET` print arrives | `PRE_MARKET` | Display live `PRE_MARKET` price & delta vs. regular close across all surfaces. **Monotonic retention**: never drop back to `H3` (`Awaiting quote`) on a transient `null` poll. |

> **Shared Monotonic Retention Rule (All Active Extended Sessions)**:
> - Within any active extended session (`OVERNIGHT`, `PRE_MARKET`, `AFTER_HOURS`), `mergeQuote()` and `Yahoo.sessionQuotes()` must **preserve `old.print`** whenever `old.print` is still accepted for `(schedule.tradeDate, schedule.session)` and `incoming.print == null` (or `incoming.print.time < old.print.time`).
> - **Stale overnight print rule across handoff**: During `3:55–3:59:59 AM`, keep holding the last valid `< 3:55 AM` overnight print even though Nasdaq's matching engine has stopped (and even if a provider returns `null` or an out-of-window timestamp). At `4:00:00 AM` (`now >= window.pre`), `H3` takes over immediately for UI binding; if an in-flight `3:59:59` response returns at `4:00:01` carrying an `OVERNIGHT` print, do **not** bind it to the UI — stay cleanly in `H3` until a `PRE_MARKET` print arrives.
> - **Single-schedule consistency**: Evaluate both the session header/label and `quote.activePrint(schedule)` against the **same** `MarketSchedule` instance per composition frame so `displayClock()` and `app.clock` can never disagree at the `4:00:00 AM` boundary.
> - **After Hours (`4:00 PM`) parity**: For consistency, apply the exact same `H3` waiting behavior during `AFTER_HOURS` (`4:00:00 PM` until first post-market print) for eligible US 23/5 tickers with an available regular quote (`◐ After Hours` | `Awaiting quote` / `◐ 盘后` | `等待报价`).

### 2.4 Exact Per-Surface Copy & Behavior (`H2` & `H3`, EN + `zh-CN`)

| Surface | `H2`: Nasdaq Handoff (`3:55–3:59:59 AM`, held `< 3:55` print) | `H3`: Pre-Market Waiting (`>= 4:00:00 AM`, before first pre print) | `H4`: Pre-Market Live (first pre print arrived) |
|---|---|---|---|
| **Watchlist Row** (`StockList.kt`) | **Height `74dp`** (unchanged):<br>EN: `☾ Overnight` (indigo) \| `137.02  -1.29%`<br>ZH: `☾ 夜盘` (indigo) \| `137.02  -1.29%`<br>*(Rows with truly 0 overnight prints, e.g. `IBKR`, stay `68dp` with no sub-row.)* | **Height `74dp`** (for eligible US 23/5 rows where `quote != null` — **zero height jump!**):<br>EN: `☀ Pre-Market` (cyan `#64D2FF`/`#006B9A`) \| `Awaiting quote` (`color.text.secondary`, `11sp` Medium)<br>ZH: `☀ 盘前` (cyan) \| `等待报价` (`color.text.secondary`, `11sp` Medium)<br>*(Held-position rows keep the compact `100 sh`/`100股` pill next to the ticker on Line 1, avoiding `74dp` sub-row flipping! Unavailable `SPCX` stays `68dp`.)* | **Height `74dp`** (replaces `Awaiting quote` in place — **zero jump!**):<br>EN: `☀ Pre-Market` \| `139.40  +0.43%`<br>ZH: `☀ 盘前` \| `139.40  +0.43%` |
| **Stock Detail Header** (`SessionDisplay.kt`) | Hero: Official regular close (`138.81`)<br>L3 EN: `[☾ Overnight]` `137.02` `-1.79 (-1.29%)`<br>L3 ZH: `[☾ 夜盘]` `137.02` `-1.79 (-1.29%)`<br>L4 EN: `Mon Dec 7 trading day · Mon 3:54 AM EST`<br>L4 ZH: `12月7日 周一交易日 · 周一 03:54 美东时间` | Hero: Official regular close (`138.81`, `At close · Fri Dec 4` / `收盘 · 12月4日 周五`)<br>L3 EN: `[☀ Pre-Market]` `Awaiting quote` (`12sp`, `color.text.secondary`)<br>L3 ZH: `[☀ 盘前]` `等待报价` (`12sp`, `color.text.secondary`)<br>L4 EN: `Mon Dec 7 trading day · Mon 4:00 AM EST` *(cyan dot)*<br>L4 ZH: `12月7日 周一交易日 · 周一 04:00 美东时间` *(cyan dot)* | L3 EN: `[☀ Pre-Market]` `139.40` `+0.59 (+0.43%)`<br>L3 ZH: `[☀ 盘前]` `139.40` `+0.59 (+0.43%)`<br>L4 EN: `Mon Dec 7 trading day · Mon 4:00 AM EST`<br>L4 ZH: `12月7日 周一交易日 · 周一 04:00 美东时间` |
| **Stock Detail `1D` Chart** (`DayChart.kt`) | Overnight indigo trace ends cleanly at last `< 3:55 AM` sale (`03:54`). Never falsely flagged stale if `headerQuoteTime - lastSaleTime <= 600s`. | Preserves completed overnight trace (`21:00–03:54`) in `OVERNIGHT` band; `PRE` band shaded and empty until first `4:00 AM` bar arrives. Never fabricates bars. | Plots live `PRE` 5m candles + merges 15s quote ticks cleanly as today. |
| **`2×2` Widget** (`StockWidget.kt`) | Row (`R.id.company`): `☾ 137.02` (`W2-Wide >= 188dp`: `☾ 137.02 -1.29%`) — same EN & ZH.<br>Footer: `☾ Overnight` \| `Close · Fri Dec 4` (`☾ 夜盘` \| `收盘 · 12月4日 周五`). | Row (`R.id.company`): **`View.GONE`** (ticker vertically centered cleanly — avoids repeating `"☀ Pre"` 4× in `168×162dp` and preserves v0.1.7 zero-clipping rule; never shows stale overnight price).<br>Footer: **`☀ Pre-Market`** \| `Close · Fri Dec 4` (`W1 < 155dp`: `☀ Pre` \| `Fri Dec 4`) · ZH: **`☀ 盘前`** \| `收盘 · 12月4日 周五` (`W1`: `12/4 周五`). | Row (`R.id.company`): `☀ 139.40` (`W2-Wide`: `☀ 139.40 +0.43%`).<br>Footer unchanged (`☀ Pre-Market` / `☀ 盘前`). |
| **`2×4` Widget** (`StockWidget.kt`) | Row: `☾ Overnight 137.02 -1.29%` (`W3`: `☾ Night …`, `W3-Min`: `☾ 137.02 -1.29%`) · ZH: `☾ 夜盘 137.02 -1.29%`. | Row (for `quote != null`, `9.5dp` SemiBold `tnum`, `☀ Pre`/`☀ 盘前` in cyan + rest in `color.text.secondary`):<br>- `W4 >= 290dp`: EN **`☀ Pre · Awaiting quote`** (`106dp`) · ZH **`☀ 盘前 · 等待报价`** (`76dp`)<br>- `W3 240–289dp`: EN **`☀ Pre · Awaiting`** (`80dp`) · ZH **`☀ 盘前 · 等待报价`** (`76dp`)<br>*(Unavailable `SPCX`: `View.GONE`.)*<br>Footer: `☀ Mon Dec 7 trading day · Close · Fri Dec 4` \| `Mon 4:00 AM ↻` (see §5). | Row: `☀ Pre 139.40 +0.43%` (`W3-Min`: `☀ 139.40 +0.43%`) · ZH: `☀ 盘前 139.40 +0.43%`. |
| **`4×4` Widget** (`StockWidget.kt`) | Row: `☾ Overnight 137.02 -1.29%` (`W3`: `☾ Night …`) · ZH: `☾ 夜盘 137.02 -1.29%`. | Row (for `quote != null`, replaces Company Name cleanly so rows don't flash Company Name for 36s between Overnight and Pre):<br>- `W4 >= 290dp`: EN **`☀ Pre · Awaiting quote`** · ZH **`☀ 盘前 · 等待报价`**<br>- `W3 < 290dp`: EN **`☀ Pre · Awaiting`** · ZH **`☀ 盘前 · 等待报价`**<br>*(Unavailable `SPCX` keeps Company Name.)*<br>Header: `[☀ Pre-Market]` (`[☀]` `W3`) / `[☀ 盘前]` · Footer: `Close · Fri Dec 4` \| `☀ Mon Dec 7 trading day`. | Row: `☀ Pre 139.40 +0.43%` · ZH: `☀ 盘前 139.40 +0.43%`. |

---

## 3. Chinese Timezone Label (`GMT-05:00` → `美东时间`)

### 3.1 Observed Issue & Root Cause
Under `zh-CN`, `Language.kt:28` maps `"EEE h:mm a z" -> "E HH:mm z"`. Android's ICU / `java.time` has no short localized abbreviation for `America/New_York` in `Locale.SIMPLIFIED_CHINESE`, so pattern `z` outputs **`GMT-05:00`** (EST) or **`GMT-04:00`** (EDT) in List headers, Detail headers, and closed-market `LiveStatus` captions — while the `1D` chart axis and early-close widgets already say **`美东`**.

### 3.2 Selected Rule: `美东时间` (Full) + `美东` (Compact / Chart Axis)
- **Why `美东时间` over `美东标准时间` / `美东夏令时间`**:
  1. **Covers both EST (`UTC-05:00`) and EDT (`UTC-04:00`) cleanly** with one universal financial label familiar across Chinese US-stock platforms (Futu/moomoo, Tiger, Xueqiu).
  2. **Saves ~22dp horizontally** vs. 6-character `美东标准时间`/`美东夏令时间`, keeping `12月7日 周一交易日 · 周一 04:00 美东时间` on a single unclipped line on `393dp` phones.
  3. **Pairs directly with `美东`** already used in `chart_readout_sale`, `venue_tsx`, `DayChart` X-axis, and early-close widgets.
- **English (`en-US`) unchanged**: Continues showing `EST` / `EDT` in full wall-clock timestamps (`Sun 10:48 PM EST`, `Mon 4:00 AM EDT`) and `ET` on the `1D` chart axis and compact early-close strings.

### 3.3 Complete `zh-CN` Zone Replacement Matrix (Both Standard & Daylight Time)

Implement a single shared helper (e.g. `MarketSchedule.zoneLabel(compact: Boolean)`) invoked by `MarketSchedule.timeLabel()` whenever a format pattern contains `z` under `zh-CN`, and by `DayChart.kt:198` for the X-axis unit:

| `ZoneId` | Offsets Covered | `en-US` (Full / Axis) | `zh-CN` Full (Headers, Detail L3/L4, `LiveStatus` Closed) | `zh-CN` Short (`1D` Chart Axis, Scrub Readout, Early-Close Widget) |
|---|---|---|---|---|
| **`America/New_York`** (US 23/5) | **EST (`-05:00`) & EDT (`-04:00`)** | `EST` / `EDT` · Axis `ET` | **`美东时间`** | **`美东`** *(including `< 345dp` Fold Cover — `20dp` fits the `44dp` Y-axis gutter cleanly; never leak `ET` into Chinese UI!)* |
| **`America/Toronto`** (TSX) | **EST (`-05:00`) & EDT (`-04:00`)** | `EST` / `EDT` · Axis `ET` | **`美东时间`** | **`美东`** |
| **`America/Chicago`** (CME Globex) | CST (`-06:00`) & CDT (`-05:00`) | `CST` / `CDT` | **`美中时间`** | **`美中`** |
| **`Europe/London`** (LSE) | GMT (`+00:00`) & BST (`+01:00`) | `GMT` / `BST` | **`伦敦时间`** | **`伦敦`** |
| **`Asia/Hong_Kong`** (HKEX) | HKT (`+08:00`) | `HKT` | **`香港时间`** | **`港时`** |
| **`UTC` / `Etc/UTC`** (Crypto) | UTC (`+00:00`) | `UTC` | **`UTC`** | **`UTC`** |
| **Other unknown provider zone** | Any | Pattern `z` | Pattern `z` fallback | Pattern `z` fallback |

### 3.4 Every Audited User-Visible `z` Surface Under `zh-CN`

| Surface & Source Site | Before (0.1.7 Bug) | After (v0.1.8 — Both EST `-05:00` & EDT `-04:00`) |
|---|---|---|
| **Stock List header (active extended, full)** (`MarketSchedule.kt:116`) | `12月7日 周一交易日 · 周日 22:48 GMT-05:00` | **`12月7日 周一交易日 · 周日 22:48 美东时间`** |
| **Stock List header (paused/closed, full)** (`MarketSchedule.kt:130–131`) | `休市暂停 · 12月8日 周二交易日 今晚 21:00 开盘 · 周一 20:30 GMT-05:00` | **`休市暂停 · 12月8日 周二交易日 今晚 21:00 开盘 · 周一 20:30 美东时间`** |
| **Stock Detail Line 3 (closed/paused, full)** (`SessionDisplay.kt:106`) | `[已休市] 周末 · 周六 14:00 GMT-05:00` | **`[已休市] 周末 · 周六 14:00 美东时间`** |
| **Stock Detail Line 4 (active extended, full)** (`MarketSchedule.kt:116`) | `12月7日 周一交易日 · 周一 04:00 GMT-05:00` | **`12月7日 周一交易日 · 周一 04:00 美东时间`** |
| **`LiveStatus` closed caption (List & Detail)** (`StockList.kt:284`) | `截至 周五 20:00 GMT-05:00` | **`截至 周五 20:00 美东时间`** |
| **`1D` Chart X-axis right gutter** (`DayChart.kt:198`) | `美东` (`>= 345dp`), `ET` (`< 345dp`), `GMT±…` (non-US) | **`美东`** (US/TSX at all widths) · **`美中`** / **`伦敦`** / **`港时`** / **`UTC`** |
| **`1D` Chart overnight scrub readout** (`strings.xml`) | `成交 · 21:02 美东` | **`成交 · 21:02 美东`** *(already aligned)* |
| **Early-close widgets & TSX schedule** (`StockWidget.kt`, `strings.xml`) | `提前收盘 13:00 美东` / `TSX · 美东 09:30–16:00` | *(already aligned)* |

---

## 4. Keep Foreground Real-Time Polling Active During Edit Watchlist

### 4.1 Observed Issue & Root Cause
`MainActivity.kt:154` sets `val watching = !edit && (page == "Stocks" || searchDetail != null)` and line `235` sets `LocalQuotesVisible provides (page == "Stocks" && !edit)`. Opening `Edit Watchlist` stops foreground polling, causing:
1. On **Two-Pane (Fold 8)**: the visible right-hand `StockDetail` freezes and trips `LiveStatus`'s `2 × cadence` threshold, falsely displaying **`Delayed · Retrying`** / **`行情延迟 · 重试中`**.
2. On **Single-Pane (Phones)**: reordering for `> 20–60s` and tapping `Done` briefly flashes **`Delayed · Retrying`** / **`行情延迟 · 重试中`** and shows stale quotes.

### 4.2 v0.1.8 Specification (Supersedes `refresh-v016.md` §3.5 Edit Pause)
1. **Treat `Edit Watchlist` as part of the foreground `Stocks` market screen**:
   - Keep `watching = (page == "Stocks" || searchDetail != null)` and `LocalQuotesVisible = (page == "Stocks")` regardless of `edit`.
   - Continue foreground quote polling (`10s` Regular / `15s` Pre, Post, Crypto / `30s` Overnight) uninterrupted while `Edit Watchlist` is open.
   - Continue pausing foreground polling only when a full modal overlay completely leaves the market screen (`Settings`, `News`, or `Search` without `searchDetail`). When returning from `Settings`/`News`/`Search`, trigger an immediate catch-up poll without showing `"Delayed · Retrying"` / `"行情延迟 · 重试中"` merely because polling was paused while that overlay was open.
2. **`LiveStatus` Visibility While Editing**:
   - **Single-Pane `Edit Watchlist`**: Keep `EditWatchlist`'s clean header (`Edit Watchlist` / `Drag to reorder · Tap − to remove` + `Done`) **unchanged** — do not add `LiveStatus` to the single-pane edit bar. When the user taps `Done`, `StockList`'s `LiveStatus` is already live and fresh.
   - **Two-Pane `Edit Watchlist`**: Left sidebar stays unchanged (`EditWatchlist`); right-hand `StockDetail` continues showing its live `LiveStatus` footer (`● Live · Updated …` / `● 实时 · 更新于 …`) and live chart/price ticks uninterrupted.
3. **Drag Stability Invariant**: Live quote updates arriving while `Edit Watchlist` is open must never cancel or reset an active drag gesture (`EditWatchlist` keys drag state strictly on `state.tickers`, not `state.snapshot.quotes`).

---

## 5. Copy Unification: `"trading day"` (EN) & `"交易日"` (`zh-CN`)

### 5.1 Audit of Every `"day"` vs `"trading day"` Occurrence
Source audit found `"day"` instead of `"trading day"` in **three** English code paths, while Chinese already used **`交易日`** consistently across all paths:
1. `MarketSchedule.kt:118` (compact `< 360dp` / `fontScale >= 1.2f` List header & Detail Line 4): `"$day day · ..."` → **`"Mon Dec 7 day · Sun 10:48 PM"`**
2. `StockWidget.kt:188` (`2×4` Medium widget footer, both `W3` and `W4`): `"$tag · $baseline"` → **`"☾ Mon Dec 7 day · Close · Fri Dec 4"`** / **`"☾ Dec 7 day · Close · Fri Dec 4"`**
3. `StockWidget.kt:192` (`4×4` Large widget footer on `W3 < 290dp`): `"${session.glyph} $day day"` → **`"☾ Mon Dec 7 day"`**

### 5.2 Unified Exact Bilingual Strings (Zero Bare `"day"` Anywhere)

All widths below verified at `9sp` (`tnum`) for widget footers and `11–12sp` for app headers, including widest dates (`Wed Sep 30` / `Tue Sep 29` / `12月30日 周三`):

| Surface & Width Tier | `en-US` (v0.1.8 Unified) | `zh-CN` (v0.1.8 Unified) |
|---|---|---|
| **Stock List header — Full (`>= 360dp`, active extended)** | `Mon Dec 7 trading day · Sun 10:48 PM EST` | `12月7日 周一交易日 · 周日 22:48 美东时间` |
| **Stock List header — Compact (`< 360dp` / `fontScale >= 1.2×`)** | **`Mon Dec 7 trading day · Sun 10:48 PM`** *(was `Mon Dec 7 day …`; fits 1 line at `345dp`, wraps cleanly at `1.2×`)* | **`12/7 周一交易日 · 周日 22:48`** |
| **Stock Detail Line 4 — Full (`>= 360dp`)** | `Mon Dec 7 trading day · Sun 10:48 PM EST` *(early post appends `· Ends 5:00 PM`)* | `12月7日 周一交易日 · 周日 22:48 美东时间` *(early post appends `· 17:00 结束`)* |
| **Stock Detail Line 4 — Compact (`< 360dp` / landscape)** | **`Mon Dec 7 trading day · Sun 10:48 PM`** | **`12/7 周一交易日 · 周日 22:48`** |
| **`4×4` Widget Footer — `W4` (`>= 290dp`) & `W3` (`< 290dp`)** | Left: `Close · Fri Dec 4`<br>Right: **`☾ Mon Dec 7 trading day`** *(unified on `W3` too; `190–202dp <= 244dp` inner width!)*<br>*(Pre: `☀ Mon Dec 7 trading day` · Post: `◐ Fri Dec 4 trading day` · Early post: `◐ Ends 5:00 PM ET`)* | Left: `收盘 · 12月4日 周五` *(`W3 < 290dp`: `收盘 · 12/4 周五`)*<br>Right: **`☾ 12月7日 周一交易日`** *(`W3 < 290dp`: `☾ 12/7 周一交易日`)*<br>*(Pre: `☀ …` · Post: `◐ …`)* |
| **`2×4` Widget Footer — `W4` (`>= 290dp`, `312–336dp`)** | Left: **`☾ Mon Dec 7 trading day · Close · Fri Dec 4`** *(Pre: `☀ Mon Dec 7 trading day · Close · Fri Dec 4` · Post: `◐ Post · Close · Fri Dec 4`; `198–210dp <= 218–242dp` left budget)*<br>Right: `Sun 10:48 PM ↻` | Left: **`☾ 12月7日 周一交易日 · 收盘 · 12月4日 周五`** *(Pre: `☀ …` · Post: `◐ 12月4日 周五交易日 · 收盘 · 12月4日 周五` or `◐ 盘后 · 收盘 · 12月4日 周五`)*<br>Right: `周日 22:48 ↻` |
| **`2×4` Widget Footer — `W3` (`240–289dp`, Fold Cover `5×6` `268dp`)** | Left: **`☾ Dec 7 trading day · Fri Dec 4`** *(Pre: `☀ Dec 7 trading day · Fri Dec 4` · Post: `◐ Post · Close · Fri Dec 4`; `146–154dp <= 176dp` @ `268dp` — keeps full `trading day` unclipped!)*<br>Right: `Sun 10:48 PM ↻` | Left: **`☾ 12/7 周一交易日 · 收盘 · 12/4 周五`** *(`148dp <= 186dp` @ `268dp`)*<br>Right: `周日 22:48 ↻` |
| **`2×2` Widget Footer — `W2` (`>= 155dp`) / `W1` (`< 155dp`)** | `☾ Overnight` \| `Close · Fri Dec 4` *(Pre: `☀ Pre-Market` · Post: `◐ After Hours`; `W1`: `☾ Night` / `☀ Pre` / `◐ Post` \| `Fri Dec 4` — unchanged, no `"day"` phrase)* | `☾ 夜盘` \| `收盘 · 12月4日 周五` *(`W1`: `☾ 夜盘` \| `12/4 周五` — unchanged)* |
| **Reopen Captions (Paused / Weekend / Holiday)** | Full: `Mon Dec 7 trading day starts Sun 9:00 PM` *(unchanged)*<br>Compact: `Mon Dec 7 starts Sun 9 PM` *(unchanged — verb-led, no bare `"day"`)* | Full & Compact: `12月7日 周一交易日 周日 21:00 开盘` *(unchanged — already uses `交易日`)* |

> **Hard Check**: Zero user-visible strings may contain the pattern `"<date> day"` (e.g., `"Mon Dec 7 day"`, `"Dec 7 day"`, `"Fri Dec 4 day"`). In `zh-CN`, always pair trade dates with **`交易日`** (never bare `日` as a synonym for trading day).

---

## 6. Position Form Keyboard Accessibility in Landscape

### 6.1 Observed Issue & Root Cause (`PositionCard.kt:117–166`, `AndroidManifest.xml:5`)
In landscape on Fold 8 (both `Dialog` in Two-Pane and `ModalBottomSheet` on compact/short screens), opening the soft keyboard covers the **`Save Position` / `保存持仓`** button:
1. `MainActivity` omits `android:windowSoftInputMode="adjustResize"`.
2. `Dialog(onDismissRequest = close)` uses default `DialogProperties(decorFitsSystemWindows = true)`, so `imePadding()` inside `body()` does not resize or shift the dialog above the IME window.
3. `ModalBottomSheet` applies `.imePadding()` inside the scrollable `Column` rather than on the sheet container, and `Save Position` sits at the bottom of the scroll content below `Acquired Date` + helper text.

### 6.2 Exact UX & Layout Contract (Always-Reachable Save)

Split `PositionEditor` into **three vertical zones** inside an IME-constrained root container:
1. **Top Header (Fixed, non-scrolling)**:
   - `Add Position · NVDA` / `Edit Position · NVDA` (`19sp` Bold, or `17sp` Bold when available height `< 320dp`) + `×` close button (`48×48dp` target), plus `Current price: $138.81` (`12sp`, `color.text.secondary`).
   - Padding: `paddingHorizontal = 18dp`, `paddingTop = 14dp`, `paddingBottom = 8dp` (`10dp` / `6dp` when landscape height `< 480dp`).
2. **Middle Form Body (`Modifier.weight(1f, fill = false).verticalScroll(scrollState)`)**:
   - Contains `Shares` (`ImeAction.Next` → moves focus to `Average Cost`), `Average Cost` (`ImeAction.Done` → clears focus / dismisses IME), derived `Total Cost` summary strip, `Acquired Date` selector + `Today` button + helper caption, and (in Edit mode) `Split adjustments` history + destructive `Remove Position` text button.
   - Use `verticalArrangement = Arrangement.spacedBy(8.dp)` (`6.dp` in landscape `< 480dp`) and `paddingHorizontal = 18dp`, `paddingBottom = 12dp`.
   - Ensure focused inputs bring themselves cleanly into view inside the scroll area (never obscured behind the sticky footer).
3. **Bottom Sticky Save Bar (Pinned directly above IME / bottom safe area)**:
   - `HorizontalDivider(thickness = 0.5.dp, color = Color(p.divider))` + `Box(Modifier.fillMaxWidth().background(Color(p.surface)).padding(horizontal = 18.dp, vertical = 10.dp))` (`vertical = 8.dp` in landscape `< 480dp`).
   - Full-width **`Save Position` / `保存持仓`** primary button (`height = 48dp`, `radius = 12dp`, `color.accent.interactive`; `height = 44dp` allowed if visible height above IME `< 260dp`).
   - **Ultra-short viewport safety valve**: If the remaining height above the IME ever drops below **`180dp`** (e.g., split-screen landscape + tall IME), fall back to placing `Save Position` inside the single scrollable `Column` with bottom `imePadding()` so the active text field is never squeezed below `64dp` while Save remains cleanly scrollable into view.

### 6.3 Host-Specific Window & Inset Rules

| Host & Breakpoint | Required Host Configuration | Behavior With Landscape Keyboard Open |
|---|---|---|
| **Activity (`AndroidManifest.xml`)** | Add `android:windowSoftInputMode="adjustResize"` on `MainActivity`. | Ensures IME window insets propagate reliably under `enableEdgeToEdge()`. |
| **`Dialog` (Two-Pane / Fold Inner, `screenWidthDp >= 600 && screenHeightDp >= 480`)** | Use `Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false))`. Wrap the `Surface` inside a full-size scrim `Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 24.dp, vertical = 16.dp), contentAlignment = Alignment.Center)`. Constrain `Surface` to `Modifier.widthIn(max = 440.dp).fillMaxWidth().heightIn(max = 640.dp)` with `20dp` radius. | Dialog container shrinks/shifts cleanly into the exact area above the keyboard. Header stays visible, form fields scroll smoothly in the middle, and **sticky `Save Position` stays pinned directly above the keyboard** (1 tap, zero keyboard dismissal required). |
| **`ModalBottomSheet` (Phone Portrait & Phone Landscape, `screenWidthDp < 600 \|\| screenHeightDp < 480`)** | Use `ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), contentWindowInsets = { WindowInsets(0) })` and apply `Modifier.fillMaxWidth().navigationBarsPadding().imePadding()` on the root container `Column` (wrapping Header + scrollable Body + Sticky Save Bar). Cap width cleanly (`<= 560dp` in landscape). | Sheet lifts cleanly above the IME without double bottom padding. Header + active input scroll smoothly in the middle, and **sticky `Save Position` sits right above the keyboard** (or scrolls cleanly into view if height above IME `< 180dp`). |

---

## 7. v0.1.8 Mockup Index (`@2x` PNGs under `mockups/png/`, `< 300 KB`)

| Deliverable | Demonstrates | Canvas (`dp`) | HTML | PNG (`@2x`) |
|---|---|---|---|---|
| **Stock List — Nasdaq Handoff (EN Dark)** | `3:58 AM EST` `H2` held overnight prints (`NVDA 137.02`), Arca `VOO` active, `IBKR` clean, `"trading day"`, static green `Live` dot | `393 × 852` | [list-handoff-nasdaq-dark.html](mockups/list-handoff-nasdaq-dark.html) | [list-handoff-nasdaq-dark.png](mockups/png/list-handoff-nasdaq-dark.png) |
| **Stock List — Nasdaq Handoff (EN Light)** | Same `3:58 AM EST` `H2` handoff state in Light theme | `393 × 852` | [list-handoff-nasdaq-light.html](mockups/list-handoff-nasdaq-light.html) | [list-handoff-nasdaq-light.png](mockups/png/list-handoff-nasdaq-light.png) |
| **Stock Detail — Pre-Market Waiting (简体中文 Dark)** | `04:00 美东时间` `H3` `[☀ 盘前] 等待报价`, `美东时间` header (no `GMT-05:00`), `美东` chart axis, preserved overnight trace, static green dot | `393 × 852` | [detail-waiting-pre-zh-dark.html](mockups/detail-waiting-pre-zh-dark.html) | [detail-waiting-pre-zh-dark.png](mockups/png/detail-waiting-pre-zh-dark.png) |
| **Stock Detail — Pre-Market Waiting (简体中文 Light)** | Same `04:00 美东时间` `H3` Pre-Market waiting state in Light theme | `393 × 852` | [detail-waiting-pre-zh-light.html](mockups/detail-waiting-pre-zh-light.html) | [detail-waiting-pre-zh-light.png](mockups/png/detail-waiting-pre-zh-light.png) |

---

## 8. Codex Implementation Conformance Checklist (v0.1.8)

- [ ] **#1 Idle Redraw / Battery**:
  - Remove `rememberInfiniteTransition` from `LiveStatus` (`StockList.kt:294–298`); render a **static `5dp` green dot (`alpha = 1.0f`)** at rest (optional bounded `360ms` one-shot pulse strictly on displayed quote change, never on no-op ticks).
  - Verify `ChartSkeleton` and `LoadingBar` infinite shimmers unmount immediately when loading ends, and verify `displayClock()` stays once-per-minute.
  - Scope `pollStatus` reads inside `LiveStatus` so unchanged no-op ticks produce `0` continuous redraws (`0 fps` idle, zero continuous `GraphicsLayer` blur invalidation, UIAutomator settles cleanly).
- [ ] **#2 Overnight → Pre-Market Handoff**:
  - Make `mergeQuote()` and `Yahoo.sessionQuotes()` monotonically retain a valid held `SessionPrint` for the active `(tradeDate, session)` when a poll returns `null` or an older timestamp.
  - Hold Nasdaq's last valid `< 3:55 AM` overnight print idempotently throughout `3:55–3:59:59 AM` (`H2`), while Arca continues accepting prints until `4:00 AM`.
  - At `4:00:00 AM` (`H3`), bind all eligible US 23/5 tickers to one stable Pre-Market waiting state (`List` `74dp` row `☀ Pre-Market | Awaiting quote` / `☀ 盘前 | 等待报价`; `Detail` `[☀ Pre-Market] Awaiting quote` / `[☀ 盘前] 等待报价`; `2×4` & `4×4` `☀ Pre · Awaiting quote` / `☀ Pre · Awaiting` / `☀ 盘前 · 等待报价`; `2×2` centered ticker with `☀ Pre-Market` / `☀ 盘前` footer) — never alternating with overnight-missing or jumping row heights.
  - Bind `H4` live Pre-Market prints monotonically once received; evaluate header & `activePrint` against the same `MarketSchedule` instance.
- [ ] **#3 Chinese Timezone Label**:
  - Replace `java.time` pattern `z` under `zh-CN` (`Language.kt` / `MarketSchedule.timeLabel()`) so `America/New_York` and `America/Toronto` render **`美东时间`** for both EST (`-05:00`) and EDT (`-04:00`) in List headers, Detail Line 3/4, and closed `LiveStatus` (`截至 … 美东时间`). Never display `GMT-05:00` or `GMT-04:00`.
  - Map other built-in venues (`America/Chicago` → `美中时间`/`美中`, `Europe/London` → `伦敦时间`/`伦敦`, `Asia/Hong_Kong` → `香港时间`/`港时`, `UTC` → `UTC`).
  - Render **`美东`** on `DayChart` X-axis under `zh-CN` at all widths (including `< 345dp` Fold Cover).
- [ ] **#4 Edit Watchlist Polling**:
  - Remove `!edit` from `watching` and `LocalQuotesVisible` in `MainActivity.kt` so foreground quote polling continues while `Edit Watchlist` is open (and Two-Pane right `StockDetail` stays live without showing `"Delayed · Retrying"` / `"行情延迟 · 重试中"`).
  - Keep `EditWatchlist` header unchanged and ensure incoming quote updates never disrupt drag gestures.
- [ ] **#5 `"day"` → `"trading day"` Unification**:
  - Replace `"$day day"` in `MarketSchedule.kt:118` and `"day"` in `StockWidget.kt:188, 192` with **`trading day`** (exact `W3`/`W4` strings in §5.2). Confirm Chinese uses **`交易日`** uniformly (`W3` compact `2×4`/`4×4` uses `12/7 周一交易日` to avoid truncation).
- [ ] **#6 Position Form Landscape Keyboard**:
  - Add `android:windowSoftInputMode="adjustResize"` on `MainActivity`.
  - Split `PositionEditor` into fixed Header + scrollable Body (`weight(1f, fill = false).verticalScroll(...)`) + sticky `Save Position` footer (with `< 180dp` ultra-short fallback into scroll).
  - Configure `Dialog` with `DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)` + `.safeDrawingPadding().imePadding()` wrapper, and `ModalBottomSheet` with `contentWindowInsets = { WindowInsets(0) }` + `.navigationBarsPadding().imePadding()` on the root sheet container so Save stays reachable in landscape on both phones and Fold 8.
