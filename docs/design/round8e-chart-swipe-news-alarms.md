# Round 8e (v0.1.9 Addendum) — Chart Swipe Paging, Collapsed News Entry & Widget Alarm Precision

Follow-up addendum to [round8-v019.md](round8-v019.md) and [round8d-2x2-row-cap.md](round8d-2x2-row-cap.md), based on physical **Samsung Galaxy Z Fold 8** testing of tip **`56b6088`** (v0.1.9, `versionCode 10`).

Source references are to `src/android/app/src/main/java/info/zhuoyin/marketviewer/{DayChart.kt, TradeDayPager.kt, StockDetail.kt, BusinessNews.kt, StockList.kt, MainActivity.kt, MarketApplication.kt, Yahoo.kt, WidgetRefresh.kt, Overlays.kt}`, `src/android/app/src/main/AndroidManifest.xml`, `src/android/app/src/main/res/values{,-zh-rCN}/strings.xml`, and `tests/android/` at `56b6088`.

---

## 0. Decision Summary

| # | Area | Fold 8 Finding (`56b6088`) | Round 8e Design Decision |
|---|---|---|---|
| **1** | **Detail `1D` Chart Horizontal Swipe** (§1) | `‹ ›` buttons page through all 6 trading days with correct `%`, but swiping horizontally on the chart itself does not change pages. | Fix 4 compounding defects in `DayChart.kt` & `TradeDayPager.kt`: add `pageable` / `rememberUpdatedState` to stable `pointerInput(symbol, day)` keys (preventing stale `pageable=false` and live-tick cancellation); raise scrub activation from `200 ms` to OS-aligned **`longPressTimeout` (`viewConfiguration.longPressTimeoutMillis.coerceIn(300L, 500L)` = `400 ms` default)** with `Final`-pass consumption check and haptic confirmation (`LongPress`); lock `HorizontalPager(userScrollEnabled = !scrubbing)` during active scrub with `finally` cleanup; lower `PagerDefaults.flingBehavior` positional snap threshold from `50%` → **`25%`** (`pagerSnapDistance = atMost(1)`, velocity `400 dp/s`). Consistent with `reverseLayout = true`: swipe **right** = `‹` older, swipe **left** = `›` newer. |
| **2** | **Collapsed-by-Default News Entry** (§2) | v0.1.9 removed the bottom dock, all routes, and all fetching — stopping auto-open, but leaving no way to reach news at all. | Add a **collapsed-by-default `"News"` disclosure card** at the bottom of `StockDetail` (below `PositionCard`, above attribution footer), plus an optional **`Business News`** item in the `•••` overflow menu opening the existing `NewsScreen` sheet. **Never auto-opens** (zero dock, `page == "News"` cold-restore guard kept). Re-enable news fetching **strictly on demand** when expanded/opened (zero launch, poll, or widget requests; 5-minute in-memory TTL cache per symbol via `MarketData.symbolNews(symbol)`). Article taps use the existing **`Context.openNews(url)`** (`ACTION_VIEW` + `CATEGORY_BROWSABLE`). |
| **3** | **Widget Refresh Alarm Precision** (§3) | `setAndAllowWhileIdle` without `SCHEDULE_EXACT_ALARM` + non-expedited `QuoteWorker` fired up to **181 s late** on Fold 8. | **Do NOT use `USE_EXACT_ALARM`** (disqualified by Google Play policy). Declare optional **`SCHEDULE_EXACT_ALARM`** + `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` receiver. When granted (or API `< 31`), use **`setExactAndAllowWhileIdle`** + expedited `QuoteWorker` (`~1–5 s` awake lateness). When not granted on API 31+, keep **`setAndAllowWhileIdle`** (avoid `setWindow` alone — Android 12+ clamps it to `>= 10 min` and freezes it in Doze!) paired with a **companion delayed `OneTimeWorkRequest`** (`JobScheduler` awake fast path) + **expedited `QuoteWorker`** on alarm fire (`~5–45 s` typical awake lateness). When user selects **`1 minute`** and `!canScheduleExactAlarms()`, show an inline Settings hint directly under the widget refresh dropdown linking to **`Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM`** (package URI), re-checked on `ON_RESUME`. Include screen-off Samsung battery guardrails. |

---

## 1. Detail `1D` Chart — Horizontal Swipe Paging vs. Long-Press Scrub

### 1.1 Root Cause Analysis (`DayChart.kt:73–100` & `TradeDayPager.kt:52`)

Four separate defects combine on a physical Fold 8 to make horizontal swiping on the `1D` chart fail while synthetic `Round8DeviceTest.kt:196` (`swipeRight()`, which moves 393 dp in 200 ms and crosses slop in 4 ms) passed:

1. **Missing `pageable` in `pointerInput` keys (`DayChart.kt:73`)**:
   `Modifier.pointerInput(bars.lastOrNull()?.time, points.lastOrNull()?.time, day)` omits `pageable`. If `DayChart` composes once before `venue` resolves from `PROVIDER` to `US`, `pageable` is captured as `false`. When `days.size` updates from `1 → 6`, `pointerInput` does **not** restart if `bars`/`points`/`day` keys match — permanently trapping `DayChart` in immediate-consume scrub mode so `HorizontalPager` never receives a horizontal drag.
2. **Live-tick coroutine cancellation (`DayChart.kt:73`)**:
   Keying `pointerInput` on `bars.lastOrNull()?.time` and `points.lastOrNull()?.time` cancels and restarts the gesture coroutine mid-gesture whenever a 10–30 s live tick appends a candle or Nasdaq sale.
3. **`200 ms` timeout is too short for real thumb swipes (`DayChart.kt:86`)**:
   On a real touchscreen, thumb landing + slight settle + initial acceleration before exceeding `touchSlop` (`8 dp`) routinely takes `180–280 ms`. The moment `withTimeoutOrNull(200L)` expires, `DayChart` enters the scrub loop on `PointerEventPass.Main` (child before parent) and calls `touch.consume()` on every move event — stealing the drag from `HorizontalPager` and locking the user into crosshair scrub.
4. **Default `50%` positional snap threshold on wide Fold panes (`TradeDayPager.kt:52`)**:
   `HorizontalPager` uses `PagerDefaults.flingBehavior` whose default `snapPositionalThreshold` is `0.50f` (50% of page width) when release velocity is below `400 dp/s`. On an unfolded Fold 8 detail pane (`~520–760 dp` wide), a comfortable thumb drag of `120–180 dp` falls far short of `50%` and snaps right back to page `0`.

### 1.2 Gesture Contract & Exact Thresholds

| Parameter | Value / Formula | Rationale |
|---|---|---|
| **Long-press timeout (scrub activation)** | `viewConfiguration.longPressTimeoutMillis.coerceIn(300L, 500L)` (**`400 ms`** on standard Android / Fold 8; `300 ms` if Samsung "Short", capped at `500 ms`) | 2× longer than the broken `200 ms`, matching OS long-press muscle memory while ensuring deliberate thumb swipes always cross `touchSlop` before scrub activates. |
| **Touch slop** | `viewConfiguration.touchSlop` (platform standard **`8 dp`**, `~21–24 px` at `2.625–3.0×`) | Any pointer movement `>= touchSlop` before `longPressTimeout` aborts scrub immediately without consuming, letting `HorizontalPager` (horizontal) or `Column.verticalScroll` (vertical) claim the gesture in the very same frame. |
| **Fling velocity threshold** | `PagerDefaults.flingBehavior` standard **`400 dp/s`** (`MinFlingVelocity`) | Any quick flick faster than `400 dp/s` commits a 1-page turn regardless of drag distance. |
| **Positional snap threshold** | **`0.25f`** (`25%` of chart width, down from Compose's `0.50f` default) | A slower deliberate horizontal drag (`< 400 dp/s`) of `~95 dp` on phone or `~160 dp` on unfolded Fold 8 commits cleanly without requiring a full-width sweep. |
| **Max pages per fling** | `PagerSnapDistance.atMost(1)` | Prevents a fast flick from overshooting multiple trading days at once; each swipe advances at most 1 trading day. |
| **Scrub activation feedback** | `HapticFeedbackType.LongPress` + immediate dashed vertical crosshair & `ChartReadout` update at `lastPosition.x` | Gives unmistakable tactile + visual confirmation when press-and-hold transitions into scrub mode. |
| **Non-pageable fallback (`pageable == false`)** | Immediate press-and-drag scrub (`0 ms` delay), matching `CandleChart` (`1W–5Y`) | No `HorizontalPager` competes when `days.size == 1`; preserves v0.1.8 instant scrub. |

### 1.3 Direction Mapping (`reverseLayout = true`)

`TradeDayPager` orders `days = [D_0 (Today), D_-1, D_-2, D_-3, D_-4, D_-5]` (`index 0..5`) inside `HorizontalPager(pager, reverseLayout = true)`. Spatial order left → right matches chronological time and the indicator row (`‹  ○ ○ ○ ○ ○ ●  ›`):

| User Action on Chart | Finger Delta (`dx`) | Page Transition | Matches Button | Boundary Behavior |
|---|---|---|---|---|
| **Swipe / fling RIGHT** (left → right) | `dx > 0`, `vx > 0` | `page → page + 1` (older trading day) | **`‹`** (`Earlier trading day`) | Clamped at `days.lastIndex` (`5`, oldest day); overscroll stretch only |
| **Swipe / fling LEFT** (right → left) | `dx < 0`, `vx < 0` | `page → page - 1` (newer trading day) | **`›`** (`Later trading day`) | Clamped at `0` (`Today`); overscroll stretch only |
| **Long press (`>= 400 ms`, `< touchSlop`) + drag** | Any `dx` after activation | **No page change** (`userScrollEnabled = false` while scrubbing) | — | Crosshair tracks `x` smoothly across full chart width; releasing restores `userScrollEnabled = true` and clears `selection` |
| **Quick tap (`< 400 ms`, `< touchSlop`)** | `≈ 0` | No page change, no scrub flicker | — | Ignored cleanly |
| **Vertical drag (`|dy| >= touchSlop` before `400 ms`)** | `dy` dominant | Aborts scrub without consuming → `Column.verticalScroll` / `PullToRefreshBox` scrolls normally | — | Seamless vertical page scroll |

> [!NOTE]
> **Android System Back Gesture (edge-to-edge):** Swiping right starting within the leftmost `~24–32 dp` system edge triggers Android's Back gesture (expected OS navigation). Swipes starting anywhere inside the chart body (`x >= 32 dp`, e.g., `20% → 80%` width) go directly to `HorizontalPager`. Do **not** add `systemGestureExclusionRects` over the chart.

### 1.4 Pointer-Input State Machine Blueprint (`DayChart.kt` & `TradeDayPager.kt`)

**In `TradeDayPager.kt`:**
```kotlin
var scrubbing by remember(symbol) { mutableStateOf(false) }
val fling = PagerDefaults.flingBehavior(
    state = pager,
    pagerSnapDistance = PagerSnapDistance.atMost(1),
    snapPositionalThreshold = 0.25f,
)
HorizontalPager(
    state = pager,
    reverseLayout = true,
    beyondViewportPageCount = 1,
    userScrollEnabled = !scrubbing,
    flingBehavior = fling,
    modifier = Modifier.fillMaxWidth().testTag("tradeDayPager"),
) { index ->
    // Pass onScrubChange = { scrubbing = it } into DayChart(...)
}
```

**In `DayChart.kt`:**
1. Keep fresh data without restarting `pointerInput`:
   ```kotlin
   val latestBars by rememberUpdatedState(bars)
   val latestPoints by rememberUpdatedState(points)
   val latestPageable by rememberUpdatedState(pageable)
   val latestOnScrub by rememberUpdatedState(onScrubChange)
   val haptic = LocalHapticFeedback.current
   ```
2. Key `pointerInput` strictly on `(symbol, day)` (immutable per page) and add `Modifier.testTag("dayChartCanvas")` on `Canvas` (plus `Modifier.testTag("chartReadout")` on `ChartReadout`):
   ```kotlin
   Canvas(Modifier.fillMaxWidth().height(total).testTag("dayChartCanvas").pointerInput(symbol, day) {
       val width = size.width - 44.dp.toPx()
       fun select(x: Float) {
           val stamps = (latestBars.map { it.time } + latestPoints.map { it.time }).sorted()
           if (stamps.isEmpty() || width <= 0f) { selection = null; return }
           val stamp = day.start + (x / width * (day.end - day.start)).toLong()
           selection = stamps.minByOrNull { abs(it - stamp) }?.takeIf {
               abs(it - stamp) <= (day.end - day.start) * 12.dp.toPx() / width
           }
       }
       awaitEachGesture {
           val down = awaitFirstDown(requireUnconsumed = false)
           var lastPos = down.position
           if (latestPageable) {
               val timeout = viewConfiguration.longPressTimeoutMillis.coerceIn(300L, 500L)
               val aborted = withTimeoutOrNull(timeout) {
                   while (true) {
                       val main = awaitPointerEvent(PointerEventPass.Main)
                       val change = main.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                       if (!change.pressed || change.isConsumed) return@withTimeoutOrNull true
                       lastPos = change.position
                       if ((lastPos - down.position).getDistance() >= viewConfiguration.touchSlop) {
                           return@withTimeoutOrNull true
                       }
                       val fin = awaitPointerEvent(PointerEventPass.Final)
                       if (fin.changes.any { it.isConsumed }) return@withTimeoutOrNull true
                   }
               }
               if (aborted == true) return@awaitEachGesture
               haptic.performHapticFeedback(HapticFeedbackType.LongPress)
           }
           try {
               latestOnScrub(true)
               select(lastPos.x)
               while (true) {
                   val event = awaitPointerEvent(PointerEventPass.Main)
                   val change = event.changes.firstOrNull { it.id == down.id } ?: break
                   if (!change.pressed) break
                   select(change.position.x)
                   change.consume()
               }
           } finally {
               selection = null
               latestOnScrub(false)
           }
       }
   })
   ```
   - **Why this cannot deadlock or fight `HorizontalPager`:**
     - During the pre-long-press window, `DayChart` **never** calls `consume()`. The instant the finger moves `>= touchSlop` (or `HorizontalPager`/`verticalScroll` consumes on `Main` → observed on `Final`), `DayChart` returns from `awaitEachGesture`, so `HorizontalPager` receives every frame uncontested.
     - Once `longPressTimeout` elapses with the finger stationary, `DayChart` activates scrub, fires haptic feedback, sets `userScrollEnabled = false`, and consumes subsequent move events on `Main`.
     - The `try { ... } finally { selection = null; latestOnScrub(false) }` block guarantees `HorizontalPager` can **never** get stuck with `userScrollEnabled = false` if composition changes or a gesture is cancelled mid-scrub.

### 1.5 Instrumented Tests (`tests/android/instrumented/ChartSwipeTest.kt` or `Round8DeviceTest.kt`)

Add **two dedicated instrumented tests** targeting `"dayChartCanvas"` directly (not the outer pager container):

1. **`chartHorizontalFlingPagesBetweenTradingDays`**:
   - Launch `MainActivity` on `NVDA` (`1D`, 6 pages; `page 0 = Today`, `page 1 = prior trading day` with fixture delta `+1.23 (+0.89%)`).
   - **Fling right (older):** `ui.onNodeWithTag("dayChartCanvas").performTouchInput { swipe(Offset(width * 0.20f, centerY), Offset(width * 0.80f, centerY), durationMillis = 120L) }`.
   - Assert page transitions to `1`: prior-day readout `+1.23 (+0.89%)` is displayed and pager semantics contain `"page 2 of 6"`.
   - **Delayed-start human drag (`220 ms` pause — regression proof against old `200 ms` bug):** On page `1`, perform `down(Offset(width * 0.25f, centerY))`, `advanceEventTime(220L)`, then drag smoothly to `Offset(width * 0.75f, centerY)` over `160 ms` and `up()`. Assert page advances to `2` (`"page 3 of 6"`).
   - **Fling left (newer):** Fling left (`0.80f → 0.20f`, `120 ms`) twice on `"dayChartCanvas"` and assert return to `page 0` (`"Today"` / `"page 1 of 6"`).
2. **`chartLongPressAndDragScrubsWithoutPaging`**:
   - Launch `MainActivity` on `NVDA` (`1D`, `page 0`, `pageable = true`).
   - Record baseline readout text on `"chartReadout"`.
   - On `"dayChartCanvas"`, perform `performTouchInput`:
     1. `down(Offset(width * 0.30f, centerY))`
     2. `advanceEventTime(500L)` (exceeds `longPressTimeout` = `400 ms` while stationary)
     3. While **still holding**, verify `"chartReadout"` shows a scrubbed bar (`"Candle ·"` or `"Sale ·"`).
     4. Drag horizontally rightward across 45% of chart width (`0.30f → 0.75f` in 8 steps over `240 ms` — a gesture that would trigger paging if not scrubbing!).
     5. Assert `"chartReadout"` updated to a different (later) timestamp while holding, AND pager stayed on **`page 0`** (`"page 1 of 6"`).
     6. `up()`.
   - Assert `"chartReadout"` resets to baseline (no crosshair stuck), pager is still on `page 0`, AND a subsequent rightward fling on `"dayChartCanvas"` pages to `page 1` (proving `userScrollEnabled` was cleanly restored).

---

## 2. News — Reachable Entry, Collapsed by Default, On-Demand Fetch

### 2.1 Requirements Recap

v0.1.9 item 3 hid Business News completely (dock deleted, routes deleted, fetching removed). That eliminated the unwanted auto-open on launch, **but removed all access to news**. Zhuo only wanted it to **stop auto-opening** — users should still have a clean, reachable entry that is **collapsed by default**, fetches only on demand, and opens articles in the default browser via the hardened `Context.openNews(url)`.

### 2.2 Exact Entry Locations

#### Primary Entry — Collapsed `"News"` Section at the Bottom of `StockDetail`
- **Location in `StockDetail.kt`:** Inside `DetailColumns(compact, stats = { ... })`, directly **after `PositionCard(...)`** and **before `Box(Modifier.testTag("attribution"))`**.
  - On portrait phone & Fold unfolded two-pane (`compact == false`): sits cleanly at the bottom of the scrolling detail column below `MY POSITION`.
  - On landscape phone (`compact == true`, 64/36 split): sits in the right scrolling stats column below `MY POSITION`, keeping the landscape chart unobstructed.
- **Default state:** **Always collapsed (`newsExpanded = false`)** via `var newsExpanded by rememberSaveable(symbol) { mutableStateOf(false) }`. Switching stocks or re-entering a detail screen starts collapsed.
- **Collapsed appearance (single 48 dp row card):**
  - Container: `RoundedCornerShape(14.dp)`, `p.surface`, `0.5.dp` `p.divider` border (matches `PositionCard` and `ChartNotice`).
  - Header `Row` (`minHeight = 48.dp`, `padding(horizontal = 14.dp)`, `testTag("detailNewsToggle")`, `clickable(role = Role.Button) { newsExpanded = !newsExpanded }`, `semantics { stateDescription = ctx.getString(if (newsExpanded) R.string.a11y_expanded else R.string.a11y_collapsed) }`):
    - Left: `"News"` / `"相关新闻"` (`15sp` SemiBold `p.text`) + `"· Yahoo Finance"` (`12sp` `p.secondary`) — or `"News"` (`15sp` SemiBold) with subtle `"Yahoo Finance"` caption.
    - Right: count pill when cached & collapsed (optional, omitted before first fetch) + `16 dp` chevron (`⌄` collapsed / `⌃` expanded; static flip when `!ValueAnimator.areAnimatorsEnabled()` so zero idle animation frames).
- **Expanded appearance:**
  - `0.5.dp` `p.divider` below header.
  - **Loading (first expand, empty cache):** 3 lightweight `LoadingBar` skeleton rows (unmounts immediately when request finishes or fails → `0` idle frames).
  - **Error (`failed && articles.isEmpty()`):** `Row` with `"Unable to load news"` / `"无法加载新闻"` + `TextButton("Retry")`.
  - **Empty (`!loading && !failed && articles.isEmpty()`):** `"No recent news for %1$s"` / `"暂无 %1$s 相关新闻"` (handles unlisted tickers like `SPCX`).
  - **Populated (up to 8 articles, `testTag("detailNewsItem-$index")`):**
    - Publisher (`12sp` SemiBold `p.secondary`) + `" · ${ctx.age(article.time * 1000)}"`
    - Headline (`15sp` SemiBold `p.text`, `maxLines = 3`, `lineHeight = 20.sp`)
    - Optional `56.dp` `RoundedCornerShape(8.dp)` `AsyncImage` thumbnail (hidden when `compact`, `article.image == null`, or image load fails)
    - `Rule()` between rows, followed by a compact footer row with `ExternalLink` icon + `R.string.news_footer_hint` (`"Tap any headline to open it in your browser"` / `"点击任意标题在浏览器中打开"`).

#### Secondary Entry — Overflow Menu `•••` → `Business News` (Market-Wide Sheet)
- Keep the watchlist screen **100% dock-free** (no bottom peek bar, no swipe-up trigger, no blur layer).
- Add **`Business News` / `财经新闻`** (`R.string.menu_news`, reusing `R.string.news_title`) to the `•••` overflow menu in `StockList.kt:164–186`, between `Edit Positions` and the divider before `Settings`:
  1. `P&L` / `盈亏`
  2. `Edit Watchlist` / `编辑自选股`
  3. `Edit Positions` / `编辑持仓`
  4. **`Business News` / `财经新闻`** *(opens existing `NewsScreen` modal bottom sheet)*
  5. *(divider)* `Settings` / `设置`
- **Auto-open guarantee preserved:** Retain `MainActivity.kt:180` (`LaunchedEffect(Unit) { if (page == "News") page = "Stocks" }`) so restored process state can **never** auto-open the sheet on cold launch.

### 2.3 On-Demand Fetching Policy (Zero Background Requests)

**Yes — news fetching must be re-enabled, strictly on demand when expanded or opened:**

| Trigger | Fetches News? | Details |
|---|---|---|
| App launch (`ON_START` → `app.refresh()`) | **NO** | `newsCalls == 0`, `symbolNewsCalls == 0` |
| Foreground quote polling (`app.poll()`) | **NO** | Zero news requests on any poll tick |
| Widget refresh (`QuoteWorker`, `ScreenOn`, `ManualWidget`) | **NO** | Zero background news requests |
| Opening `StockDetail` (section collapsed by default) | **NO** | Zero eager fetch while `newsExpanded == false` |
| Pull-to-refresh on `StockDetail` while section collapsed | **NO** | Only refreshes quotes & chart |
| **Expanding `StockDetail` `"News"` section (`newsExpanded == true`)** | **YES (on demand)** | Fetches `app.yahoo.symbolNews(symbol)` if in-memory cache is absent or `> 5 min` (`300_000 ms`) old |
| Pull-to-refresh on `StockDetail` while section is already expanded | **YES** | Refreshes both chart/quotes and expanded symbol news |
| **Tapping `•••` → `Business News` (`page == "News"`)** | **YES (on demand)** | Fetches `app.yahoo.news()` if `Snapshot.news` is empty or `now - newsFetched > 300_000 ms`, saving to `Snapshot` |

**`MarketData` & `Yahoo` API design (`Yahoo.kt`):**
- Keep `suspend fun news(): List<Article>` unchanged (market-wide `"market"` / `SPY` RSS, zero breakage for existing test doubles).
- Add default method to `MarketData`:
  ```kotlin
  suspend fun symbolNews(symbol: String): List<Article> = news()
  ```
- Implement in `Yahoo`:
  ```kotlin
  override suspend fun symbolNews(symbol: String): List<Article> = withContext(Dispatchers.IO) {
      try {
          fetch(search.newBuilder().addQueryParameter("q", symbol)
              .addQueryParameter("quotesCount", "0").addQueryParameter("newsCount", "10").build(),
              YahooParser::news)
      } catch (_: IOException) {
          YahooRss.articles(fallbackGet(
              "https://feeds.finance.yahoo.com/rss/2.0/headline".toHttpUrl().newBuilder()
                  .addQueryParameter("s", symbol).addQueryParameter("region", "US")
                  .addQueryParameter("lang", "en-US").build()
          ))
      }
  }
  ```
- **In-memory symbol news cache on `MarketApplication`:**
  Bounded LRU/map (`max 12 symbols`, `symbol → Pair<Long /*fetchedMs*/, List<Article>>`, TTL `300_000 ms`). Avoids DataStore bloat and makes collapse/re-expand or back/forward navigation instant within 5 minutes.

### 2.4 Browser Launch (`Context.openNews`)

Every article tap in both `StockDetail`'s expanded `"News"` card and `NewsScreen` MUST invoke the existing **`Context.openNews(article.link)`** (`BusinessNews.kt:66–77`) using the unwrapped `Activity` (`val host = LocalActivity.current ?: ctx`):
- Validates `http`/`https` scheme + non-blank host via `webLink(url)`.
- Dispatches plain `Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE)` (adds `FLAG_ACTIVITY_NEW_TASK` only if unwrapped `activity()` is null).
- Catches `ActivityNotFoundException`, `SecurityException`, and `AndroidRuntimeException`, returning `false`.
- On `false`, displays `R.string.news_no_browser` snackbar with `R.string.news_copy_link` action copying `webLink(article.link) ?: article.link` to `ClipboardManager`.

### 2.5 Tests

1. **Instrumented test (`ArticleIntentTest.kt` — `detailNewsCollapsedByDefaultExpandsAndOpensBrowserIntent`)**:
   - Configure `FixtureApplication.testSource` with `symbolNews("NVDA")` returning 2 articles (`https://example.com/nvda-earnings`, `https://example.com/ai-chips`) and tracking `newsCalls` & `symbolNewsCalls`.
   - Launch `MainActivity`:
     - Verify watchlist has NO `"Business News"` dock (`assertDoesNotExist()`) and `newsCalls == 0`, `symbolNewsCalls == 0`.
     - Tap `NVDA` to open `StockDetail`; scroll to `onNodeWithTag("detailNewsToggle")`.
     - **Assert entry present & collapsed by default:** `detailNewsToggle` is displayed with `stateDescription == "Collapsed"`, headline `"NVDA beats Q4 estimates"` `assertDoesNotExist()`, and **`symbolNewsCalls == 0`**.
     - **Expand:** `detailNewsToggle.performClick()` → wait until headline is displayed; assert `stateDescription == "Expanded"` and `symbolNewsCalls == 1`.
     - **Article tap intent:** Install `Instrumentation.ActivityMonitor` intercepting `Intent.ACTION_VIEW` (returning `RESULT_CANCELED`), tap the headline, and assert:
       - `dispatched?.action == Intent.ACTION_VIEW`
       - `dispatched?.dataString == "https://example.com/nvda-earnings"`
       - `dispatched?.hasCategory(Intent.CATEGORY_BROWSABLE) == true`
     - **Collapse & cache reuse:** Tap `detailNewsToggle` again → headline disappears; tap once more → headline reappears from 5-min cache with `symbolNewsCalls == 1` (no second network call).
2. **Instrumented test (`Round8DeviceTest.kt` compatibility + overflow check):**
   - Existing `Round8DeviceTest.portfolioAndHistoricalChart()` lines 153 & 155 (`onNodeWithText("Business News").assertDoesNotExist()` before `menu()` and `assertEquals(0, newsCalls)`) continue to pass unchanged.
   - Add a check that opening `•••` → `"Business News"` opens `NewsScreen` on demand (`newsCalls == 1`) and tapping an article dispatches `ACTION_VIEW + CATEGORY_BROWSABLE`.
3. **Idle redraw check (`IdleRedrawTest.kt`):**
   - `detail` screen at rest (collapsed AND expanded-loaded) remains at **`0` frames rendered**.

---

## 3. Widget Refresh Precision & Exact Alarms (Without `USE_EXACT_ALARM`)

### 3.1 Root Cause of 181-Second Lateness on Fold 8 (`WidgetRefresh.kt`)

At `56b6088`, `Schedule.Alarm` (used for `Interval.One` = 1 min and `Interval.Five` = 5 min) suffers from **three compounding delays**:

1. **Inexact `setAndAllowWhileIdle` batching (`WidgetRefresh.kt:44`):**
   `alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, due, alarm)` is an **inexact** alarm. On Android 12–16 / Samsung One UI, `AlarmManagerService` applies batching/fuzz windows of **30 s to 3+ minutes** even while the device is awake (`ACTIVE`/`WORKING_SET`), and throttles `*AllowWhileIdle` alarms to **`>= 9 minutes`** during Doze.
2. **Non-expedited `QuoteWorker` dispatch lag (`WidgetRefresh.kt:80–85`):**
   When `RefreshReceiver` receives `ALARM`, `WidgetRefresh.enqueue(app, interval.minutes)` submits a **normal** (non-expedited) `OneTimeWorkRequest`. `JobScheduler` can defer normal jobs by another **10–60+ seconds** for network/power batching on Samsung One UI.
3. **Reschedule happens only after `QuoteWorker` completes (`WidgetRefresh.kt:114`):**
   If `JobScheduler` defers `QuoteWorker` (or offline retry holds it), the next alarm is delayed by the entire queue + HTTP duration, compounding drift.
4. **`SCHEDULE_EXACT_ALARM` is undeclared (`AndroidManifest.xml`):**
   Without `<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />`, `alarms.canScheduleExactAlarms()` is permanently `false` on API 31+ (`targetSdk 35`) and users cannot even grant "Alarms & reminders" in Android Settings.

### 3.2 Why `USE_EXACT_ALARM` Is Rejected

- Google Play policy restricts `android.permission.USE_EXACT_ALARM` **strictly** to alarm clock / timer apps and calendar apps. Declaring it in a stock-watchlist / widget app causes Play Store rejection and bypasses user consent for background wakeups.
- **Decision:** **Do NOT declare `USE_EXACT_ALARM`.** Use optional user-consented **`SCHEDULE_EXACT_ALARM`** plus an improved zero-permission fallback path.

### 3.3 Evaluating All Scheduling Paths (Including `setWindow` Pitfall!)

> [!WARNING]
> **Critical Android 12+ (`targetSdk >= 31`) constraint on `AlarmManager.setWindow`:**
> On `targetSdk 35` (this app), Android's `AlarmManagerService` **automatically clamps `windowLengthMillis` up to a minimum of 10 minutes (`600,000 ms`)** for apps without exact-alarm permission — even if you pass `15_000 ms` or `30_000 ms`! Furthermore, unlike `setAndAllowWhileIdle`, `setWindow` **does NOT wake from Doze** and is frozen completely until Doze ends or a maintenance window opens.
> Therefore, **replacing `setAndAllowWhileIdle` with `setWindow` on API 31+ would make lateness WORSE (up to 10 min awake, hours in Doze).** Do **not** use `setWindow` as the primary no-permission mechanism on API 31+.

> [!NOTE]
> **WorkManager constraint:** `OneTimeWorkRequest.Builder` throws `IllegalArgumentException` if `setExpedited(...)` and `setInitialDelay(...)` are combined on the same request. Expedited execution can only be used on **immediate** (`delay == 0`) workers (such as the `QuoteWorker` enqueued inside `RefreshReceiver.onReceive` when an alarm fires, or `ScreenOn`).

#### Recommended Dual-Tier Architecture (`WidgetRefresh.kt`)

1. **Manifest declarations (`AndroidManifest.xml`):**
   - Add `<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />` (API 31+ user-grantable; auto-ignored on API 26–30 where exact alarms need no permission).
   - Add `<action android:name="android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" />` to `RefreshReceiver`'s `<intent-filter>` so granting or revoking the permission in Android Settings immediately invokes `WidgetRefresh.configure(app, state)`.

2. **Path 1 — Exact Alarm Permitted (`Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()`):**
   - Cancel any companion delayed work (`"widget-short-companion"`).
   - Call `alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, due, alarm)` wrapped in `try { ... } catch (_: SecurityException) { /* fall through to Path 2 */ }` (guards against concurrent revocation race).
   - When `RefreshReceiver` receives `ALARM`, enqueue `QuoteWorker` with **`setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)`** (safe fallback if expedited quota is exhausted; `getForegroundInfo()` is already implemented in `WidgetRefresh.kt:100–108`).
   - Also keep `ACTION_SCREEN_ON` / `ACTION_USER_PRESENT` instant wake refresh as the screen-unlock fast path.

3. **Path 2 — Exact Alarm NOT Permitted (`Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms()`):**
   Run **two complementary, deduplicated triggers** so whichever scheduler fires first executes the refresh and resets both:
   - **Trigger A (Doze-capable backstop):** `alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, due, alarm)`. When it fires, `RefreshReceiver` enqueues an **expedited** `OneTimeWorkRequest<QuoteWorker>` (`OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST`, `NetworkType.CONNECTED`), eliminating the 10–60 s post-alarm `JobScheduler` lag.
   - **Trigger B (Awake-device `JobScheduler` fast path — companion delayed work):**
     Enqueue unique `OneTimeWorkRequest<QuoteWorker>` (`"widget-short-companion"`, `ExistingWorkPolicy.REPLACE`) with `.setInitialDelay(delay, TimeUnit.MILLISECONDS)` and `.setConstraints(network)` (`minutes = interval.minutes`).
     - Why this helps on Samsung Fold 8: `JobScheduler` runs independently of `AlarmManagerService`'s inexact alarm batching. While the device is awake (`ACTIVE` / `WORKING_SET` bucket) and connected, `JobScheduler` typically fires a `60 s` minimum-latency job within **`+5 to +45 s`** rather than waiting for `AlarmManager`'s `120–180 s` batch slot!
   - **Zero duplicate fetches (deduplication guarantee):**
     - `MarketApplication.refresh()` already serializes on `lock.withLock` and checks `if (timed && refreshDue(current, clock, widget) > clock.millis()) return@withLock` (`MarketApplication.kt:154`).
     - Whichever trigger fires first runs `refresh()`, updates `snapshot.attempted`, and calls `WidgetRefresh.configure(app, state)` — which immediately replaces both the alarm (`PendingIntent` overwrite) and `"widget-short-companion"` (`ExistingWorkPolicy.REPLACE`) for the next cycle. If both fire within milliseconds of each other, the second sees `refreshDue > now` and exits in `< 1 ms` with zero network traffic.
   - **Cancellation:** When `schedule != Schedule.Alarm`, cancel `alarm`, `SHORT` (`"widget-short"`), AND `"widget-short-companion"`.

4. **Chaining note (`QuoteWorker` → next `configure()`):**
   `QuoteWorker.doWork()` already chains to the next cycle via `WidgetRefresh.configure(app, app.store.state.first())` (`WidgetRefresh.kt:114`). Wrap `app.refreshWidget(minutes)` in `try { ... } finally { WidgetRefresh.configure(app, app.store.state.first()) }` so even an unexpected cancellation or exception cannot break the alarm chain!

### 3.4 Expected Lateness Comparison (Target: 1-Minute & 5-Minute Active-Hours Refresh)

| Path | Permission Required | Awake / Screen-On Lateness | Light Doze (Screen Off `~5–30 m`) | Deep Doze (Idle `> 30 m`) | Samsung "Deep Sleeping" |
|---|---|---|---|---|---|
| **Baseline (`56b6088`)**: `setAndAllowWhileIdle` + normal `QuoteWorker` | None | **+30 s to +180 s** *(181 s observed on Fold 8)* | +3 to +10 min | +9 to +15 min *(network waits for window)* | Stopped until app opened |
| **`setWindow(due, 15s)` alone** *(rejected)* | None | **+30 s to +600 s** *(API 31+ clamps window to `>= 10 min`!)* | **Deferred indefinitely** | **Deferred until maintenance window (30–60+ min)** | Stopped until app opened |
| **No-Permission Companion (Path 2)**: `setAndAllowWhileIdle` + expedited `QuoteWorker` + companion delayed `OneTimeWorkRequest` | None | **+5 s to +45 s** typical *(worst case ~90–120 s under heavy One UI throttling)* | +3 to +9 min | +9 to +15 min | Stopped until app opened |
| **User-Consented Exact (Path 1)**: `SCHEDULE_EXACT_ALARM` → `setExactAndAllowWhileIdle` + expedited `QuoteWorker` | User opt-in (`ACTION_REQUEST_SCHEDULE_EXACT_ALARM`) | **`+1 s to +5 s`** *(0–2 s alarm + 1–2 s expedited worker + HTTP)* | +1 to +9 min *(Android caps `allowWhileIdle` to 1 / 9 min in Doze)* | +9 to +15 min *(instant refresh on screen-on via `ACTION_SCREEN_ON`)* | Stopped until app opened *(unless user sets Battery → Unrestricted)* |

### 3.5 Battery Cost & Samsung One UI Considerations

Running a 1-minute `ELAPSED_REALTIME_WAKEUP` alarm continuously across a 15-hour US trading window (4 AM Pre → 8 PM Post) equals **~900 wakeups/day**:
- **Radio tail & CPU cost:** Each wakeup triggers cellular/Wi-Fi radio ramp-up (`5–10 s` LTE/5G tail state) plus JSON parse and `RemoteViews` binder IPC. On a Galaxy Z Fold 8 on 5G, 900 wakeups/day can consume **~3–6% extra battery/day** and may trigger **Samsung Device Care's "High background usage"** warning — which can prompt One UI to automatically place `market_viewer` into *Sleeping* or *Deep Sleeping* apps (ironically killing future widget updates!).
- **Existing mitigations already in place (`RefreshCalendar.kt`):**
  - Default interval remains **15 minutes** (`Interval.Fifteen`); only users who explicitly pick 1m/5m activate `Schedule.Alarm`.
  - Overnight (9 PM – 4 AM ET) is automatically capped to **5 minutes** (`maxOf(period, 300_000)`).
  - Weekends, US market holidays, and the 8–9 PM ET pause schedule **zero** periodic ticks (only 1 post-close settlement + next session open).
  - Overnight widgets use `quoteOnly` (single batched `v7/quote` call, zero per-ticker chart calls).
- **Recommended Round 8e Samsung Battery Guardrail — Screen-Off Cadence Backoff (for 1-minute mode):**
  - Nobody can view a standard Android home-screen widget while the screen is off (Samsung AoD does not host `AppWidget`s).
  - Inside `RefreshReceiver.onReceive(ALARM)` when `interval == Interval.One`:
    Check `val interactive = app.getSystemService(PowerManager::class.java).isInteractive`.
    - **If `interactive == true` (screen ON):** run the normal 1-minute refresh immediately (`~1–5 s` lateness).
    - **If `interactive == false` (screen OFF):** do **not** burn 60 wakeups/hour while the phone sits in a pocket! Instead, back off the next alarm to **`maxOf(delay, 5 * 60_000L)`** (5-minute screen-off floor) and skip the network fetch if the newest quote is `< 5 min` old. The moment the user turns on/unlocks the screen, `WidgetRefresh.listen` (`ACTION_SCREEN_ON` / `ACTION_USER_PRESENT`) immediately redraws and enqueues an expedited `QuoteWorker` (`~1–3 s` fresh!).
    - **Impact:** Cuts 1-minute battery drain and Samsung Device Care background wakeups by **~70–85%** during typical screen-off periods while preserving **exact 1-minute precision whenever the user is actually using the phone**!
  - **Optional Samsung note in Settings footer:** Keep the existing concise Doze disclaimer (`settings_widget_refresh_footer`) updated slightly for clarity; do **not** request `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (restricted by Play Store policy).

### 3.6 Settings Hint UI (API 31+, `Overlays.kt`)

**Visibility condition:**
Show **only** when ALL three hold:
1. `Build.VERSION.SDK_INT >= 31`
2. `settings.interval == Interval.One`
3. `!canExact` (live `Boolean` from `context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()`, refreshed automatically via `DisposableEffect(lifecycle)` on every `Lifecycle.Event.ON_RESUME`).

**Placement & Layout (`Overlays.kt:47–58`):**
Inside the existing `WIDGET REFRESH` `Column(card)`, directly below `SettingsDropdownRow` and separated by `Rule()`:
- Keeps `Role.DropdownList` node count strictly at **`3`** (preserving `SettingsDropdownTest.kt:36`).
- `Row(Modifier.fillMaxWidth().testTag("exactAlarmHint").clickable { context.openExactAlarmSettings() }.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp))`:
  - Left `Column(Modifier.weight(1f))`:
    - Title row: `6.dp` amber dot (`Session.PAUSED.tint(p)`) + `Label(ctx.getString(R.string.settings_exact_alarm_title), 14, p.text, weight = FontWeight.SemiBold, lines = 2)`
    - Subtitle: `Label(ctx.getString(R.string.settings_exact_alarm_body), 12, p.secondary, Modifier.padding(top = 2.dp), lines = 3, lineHeight = 16.sp)`
  - Right CTA: `Label(ctx.getString(R.string.settings_exact_alarm_action), 13, p.accent, weight = FontWeight.SemiBold)` (`"Allow ›"` / `"去开启 ›"`).

**Safe Intent Launch Helper:**
```kotlin
@RequiresApi(31)
internal fun Context.openExactAlarmSettings(): Boolean {
    val specific = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
        .setData(Uri.fromParts("package", packageName, null))
    val fallback = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
    val host = activity()
    for (intent in listOf(specific, fallback)) {
        if (host == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            (host ?: this).startActivity(intent)
            return true
        } catch (_: ActivityNotFoundException) {}
          catch (_: SecurityException) {}
          catch (_: android.util.AndroidRuntimeException) {}
    }
    return false
}
```
- When the user returns from Android Settings (`ON_RESUME`):
  1. `canExact` re-reads `alarms.canScheduleExactAlarms()`.
  2. If now `true`, the hint row disappears cleanly and `WidgetRefresh.configure(app, state)` immediately switches the pending alarm to `setExactAndAllowWhileIdle` (also handled in background by `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`).

### 3.7 Alarm & Settings Tests

1. **Unit tests (`tests/android/unit/WidgetRefreshPolicyTest.kt`):**
   Extract a pure strategy selector `internal enum class AlarmMode { Exact, InexactWithCompanion }` + `internal fun selectAlarmMode(sdkInt: Int, canScheduleExact: Boolean): AlarmMode` and test:
   - `sdkInt = 35, canScheduleExact = true` → `AlarmMode.Exact`
   - `sdkInt = 35, canScheduleExact = false` → `AlarmMode.InexactWithCompanion`
   - `sdkInt = 30, canScheduleExact = false` → `AlarmMode.Exact` (no permission required `< 31`)
   - Screen-off backoff helper: `interval = One, interactive = false` → minimum delay `>= 300_000 ms`; `interactive = true` → `60_000 ms`.
   - `SecurityException` during `setExactAndAllowWhileIdle` falls back cleanly to `setAndAllowWhileIdle` + companion work without crashing.
2. **Instrumented test (`tests/android/instrumented/SettingsDropdownTest.kt`):**
   - `exactAlarmHintAppearsForOneMinuteWhenDeniedAndOpensSystemSettings`:
     - Inject/provide `canExactAlarms: () -> Boolean` parameter on `SettingsScreen` (defaults to `Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()`).
     - With `canExactAlarms = { false }` (on API 31+ emulator):
       - At `15 minutes` (default): `onNodeWithTag("exactAlarmHint").assertDoesNotExist()`.
       - Select `"1 minute"`: `onNodeWithTag("exactAlarmHint").assertIsDisplayed()`.
       - Install `Instrumentation.ActivityMonitor` for `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM`, tap `"exactAlarmHint"`, assert dispatched intent has action `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` and data `"package:info.zhuoyin.marketviewer"`.
       - Select `"Manual only"`: `onNodeWithTag("exactAlarmHint").assertDoesNotExist()`.
     - With `canExactAlarms = { true }` and `"1 minute"` selected: `onNodeWithTag("exactAlarmHint").assertDoesNotExist()`.

---

## 4. New / Updated Strings (`en` & `zh-rCN`)

| Resource Name | English (`values/strings.xml`) | Simplified Chinese (`values-zh-rCN/strings.xml`) | Used In |
|---|---|---|---|
| `detail_news_title` | `"News"` | `"相关新闻"` | `StockDetail` collapsed news header |
| `detail_news_empty` | `"No recent news for %1$s"` | `"暂无 %1$s 相关新闻"` | `StockDetail` empty news state |
| `detail_news_unable_load` | `"Unable to load news"` | `"无法加载新闻"` | `StockDetail` news fetch error |
| `a11y_expanded` | `"Expanded"` | `"已展开"` | `StockDetail` news toggle semantics |
| `a11y_collapsed` | `"Collapsed"` | `"已折叠"` | `StockDetail` news toggle semantics |
| `menu_news` | `"Business News"` *(or reuse `news_title`)* | `"财经新闻"` | `StockList` `•••` overflow menu |
| `settings_exact_alarm_title` | `"Allow exact alarms for 1-minute updates"` | `"允许精确闹钟以按分钟刷新"` | `SettingsScreen` hint title |
| `settings_exact_alarm_body` | `"Without permission, Android may delay 1-minute widget refreshes by several minutes."` | `"未开启权限时，Android 可能会将 1 分钟小组件刷新延迟数分钟。"` | `SettingsScreen` hint subtitle |
| `settings_exact_alarm_action` | `"Allow ›"` | `"去开启 ›"` | `SettingsScreen` hint trailing CTA |

---

## 5. Verification Checklist (Zero Regressions)

- **Chart Swipe & Scrub:** `chartHorizontalFlingPagesBetweenTradingDays` (fast fling + `220 ms` pause drag + return fling) and `chartLongPressAndDragScrubsWithoutPaging` both pass on `"dayChartCanvas"`.
- **News:** `detailNewsCollapsedByDefaultExpandsAndOpensBrowserIntent` passes; `Round8DeviceTest.portfolioAndHistoricalChart` keeps `newsCalls == 0` on launch and no dock on `StockList`; `ArticleIntentTest` passes.
- **Alarms & Settings:** `WidgetRefreshPolicyTest` passes; `SettingsDropdownTest` passes (`3` dropdown rows + `exactAlarmHint` visibility & intent dispatch); `USE_EXACT_ALARM` is **not** in `AndroidManifest.xml`; `SCHEDULE_EXACT_ALARM` + `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` are present.
- **Idle Redraw Invariant:** `IdleRedrawTest` remains **`0` frames** across `list`, `detail` (collapsed and expanded), and `pnl`.
