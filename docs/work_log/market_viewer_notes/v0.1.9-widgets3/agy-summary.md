# Round 8d Design Summary — `2×2` 5-Row Cap, Tall-Cell Scaling & `MVWidgetSize` Diagnostics

- **Spec:** `/home/zyin/dev/market_viewer/docs/design/round8d-2x2-row-cap.md`
- **Mockups:** `/home/zyin/dev/market_viewer/docs/design/mockups/round8d-2x2-tall-overnight-dark.html` and `png/round8d-2x2-tall-overnight-dark.png` (83.5 KB `@2x`, showing `168×162` ref alongside Fold-tall `168×260`, `196×300`, and `220×360`).

## Root Cause (Why Fold 8 Showed 7 Rows at `56b6088`)
1. **Uncapped `visibleRows` + `40dp` `rowHeight` ceiling (`StockWidget.kt:43-48`):** On `2×2` (`R=28dp`, no footer), `height >= 215dp` computes `7` rows (`215–243dp` → 7, `244–271dp` → 8, `360dp` → 12).
2. **Portrait `(MIN_WIDTH, MIN_HEIGHT)` fallback bug (`StockWidget.kt:154-163`):** `updateAll()` never read `OPTION_APPWIDGET_MAX_WIDTH/HEIGHT`. When `OPTION_APPWIDGET_SIZES` is empty/stale (common on One UI fold/unfold/stacks), it paired portrait width with landscape height (e.g. `168×156dp` → `34.5dp` rows), causing the `weight="1"` `ListView` at real portrait height (`~260dp`) to fit `~7` rows.

## Key Design Decisions
1. **`2×2` (`Small`) capped at `<= 5` whole rows everywhere:**
   - `visibleRows(ext) = raw.coerceAtMost(5)` for `Small`; smaller cells (`132×140` cover → `4 × 30.5dp`, `196×156` inner landscape → `4 × 34.5dp`) stay **100% unchanged** from Round 8c.
   - Remove the `40.0dp` `rowHeight` ceiling on `Small` (`floor(2 * exact) / 2`), so 5 rows fill `available` evenly (`168×200` → `36.0dp`, `168×260` → `48.0dp`, `196×300` → `56.0dp`, `220×360` → `68.0dp`) with `< 2.5dp` total remainder absorbed symmetrically into top/bottom padding (zero bottom empty band, `7.5–12.8dp` One UI `R=28dp` corner clearance).
2. **Height-driven, width-validated tall-row scaling (`WidgetFit.kt`):**
   - `tallness t = ((rowHeight - 35.0f) / 21.0f).coerceIn(0f, 1f)` (`t = 0` at `<= 35.0dp` → bit-for-bit identical to Round 8c on ref/cover/landscape; clamped at `t = 1.0` for `>= 56.0dp`).
   - Font ceiling scales up to `1.16×` (`14.5 / 11.0 / 13.5 / 10.5`, icon `10.0dp`, capsule up to `50×17.0dp` with `5dp` radius + `1.5dp` price gap, proportional sparkline up to `40×21dp`), measured through the existing horizontal ladder (`showSessionChange` flag preserves `WidgetSessionLineTest`). Narrow-tall `168×260` Extended stays crisp at L3 fonts with `36×15.5` capsule and `29×18` sparkline (zero clip); `196×300` steps to `T1(1.04)` (`13/10/12/9.5`); `220×360` hits `T1(1.16)` (`14.5/11/13.5/10.5`, `39×21` sparkline). All Round 8c features preserved.
3. **Samsung One UI option/orientation resilience & `TickerService` parity:**
   - Normalize all four `MIN/MAX` options (handles swapped/zero values; portrait `(loW, hiH)`, landscape `(hiW, loH)`).
   - API 31+: `RemoteViews(Map<SizeF, RemoteViews>)` using exact `OPTION_APPWIDGET_SIZES` + normalized portrait/landscape + defensive above-max tall anchors (`220/250/280/320/360`) on `Small` (never injecting smaller keys at `loW` that could hijack `getRemoteViewsToApply`). API < 31: `RemoteViews(landscape, portrait)`.
   - Add `$dpi` to `TickerService` Intent `data` URI so Fold cover↔inner DPI shifts invalidate stale factory caches.
4. **Debug-only logcat (`MVWidgetSize`):**
   - Guarded by `ApplicationInfo.FLAG_DEBUGGABLE` (zero Gradle changes, zero release logs, zero idle redraw impact); logs raw `min`/`max`, `OPTION_APPWIDGET_SIZES`, `provider`, `orient`, `dpi`/`density`/`radius`, and `resolved` cells in `onAppWidgetOptionsChanged`, `updateAll`, and `TickerService.onGetViewFactory` (`adb logcat -d -s MVWidgetSize:D`).
5. **`2×4` & `4×4` recommendation (report only — do not change):**
   - `4×4` (`344×520` → 13 Ext / 14 Reg rows at `33.5–34.5dp`) cleanly displays the full watchlist without scrolling; `2×4` (`344×260` → 8 rows at `30.0dp`) is 2.4× wider with L0 typography and `54×18dp` sparklines so it stays legible. Keep both row counts unchanged (both automatically gain the `updateAll()` normalization fix and `MVWidgetSize` logging).
6. **Tests:**
   - Add `WidgetSizingTest` (unit: 5-row cap sweep `110..480dp`, Samsung swapped/empty option normalization), extend `WidgetPreviewTest` & `WidgetComparison` with Fold-tall `168×260`, `196×300`, `220×360` (`count == 5`, `lastWholeBottom == list.height`, uniform row height, `extraPadding <= 2.5dp`, zero clip/ellipsis), add empty-`SIZES` portrait `HostedWidgetTest` case, and keep `IdleRedrawTest` at `0` idle frames.


---

# Round 8e Addendum Summary — Cover-Tall `2×2`, Chart Swipe, Collapsed News & Exact Alarms

- **Updated `2×2` Spec:** `/home/zyin/dev/market_viewer/docs/design/round8d-2x2-row-cap.md`
- **New Spec (Items 2–4):** `/home/zyin/dev/market_viewer/docs/design/round8e-chart-swipe-news-alarms.md`

## 1. `2×2` Row Cap on Both Cover & Inner Screens (`round8d-2x2-row-cap.md` updated)
- Real Fold 8 showed **7 rows on both inner and cover screens** (`QQQ`–`AMD`), proving real Fold 8 cover cells exceed `132×140dp` (`~132–152 × 200–240dp`).
- Added tall cover windows **`132×200`** (`5 × 36.0dp`, L5 Ext / L3 Reg), **`132×240`** (`5 × 44.0dp`), and **`152×240`** (`5 × 44.0dp`, L4 Ext / `T0(1.04)` Reg) to the corner-safety proof, font-scaling tables, defensive above-max tall anchors (added `200f` → `200/220/250/280/320/360`), `WidgetSizingTest`, `WidgetPreviewTest`, `HostedWidgetTest` (both cover & inner empty-`SIZES` portrait cases), and `WidgetComparison`.

## 2. Detail `1D` Chart Horizontal Swipe vs. Long-Press Scrub (`round8e` §1)
- **Root causes (`DayChart.kt:73–100`, `TradeDayPager.kt:52`):** (a) `pageable` missing from `pointerInput` keys (can stay stuck `false` after venue resolves); (b) live-tick keys cancel mid-gesture; (c) `200 ms` timeout fires before slow human thumb swipes cross `touchSlop`, entering scrub and consuming drag events; (d) `HorizontalPager` default `50%` positional snap threshold requires `~380dp` drag on unfolded Fold 8.
- **Design:** Key `pointerInput` stably on `(symbol, day)` with `rememberUpdatedState` for `bars`/`points`/`pageable`. Require `longPressTimeout = viewConfiguration.longPressTimeoutMillis.coerceIn(300L, 500L)` (`400 ms` default) stationary (`< viewConfiguration.touchSlop`) with `Final`-pass consumption check before activating scrub; on activation trigger `HapticFeedbackType.LongPress`, lock `HorizontalPager(userScrollEnabled = !scrubbing)`, and guarantee `finally` cleanup. Configure `PagerDefaults.flingBehavior(state, PagerSnapDistance.atMost(1), snapPositionalThreshold = 0.25f)` (`400 dp/s` fling velocity). Direction matches `reverseLayout = true`: swipe **right** = `‹` older (`page + 1`), swipe **left** = `›` newer (`page - 1`).
- **Tests:** `chartHorizontalFlingPagesBetweenTradingDays` (fast fling + `220 ms`-pause drag + return fling on `dayChartCanvas`) and `chartLongPressAndDragScrubsWithoutPaging` (500 ms hold + 45% drag updates `chartReadout` while staying on page 0, then restores paging).

## 3. Collapsed-by-Default News Entry (`round8e` §2)
- **Placement:** Primary **collapsed-by-default `"News"` disclosure card** at the bottom of `StockDetail` (below `PositionCard`, above attribution; `rememberSaveable(symbol) { false }`), plus secondary `•••` overflow item **`Business News`** opening the existing `NewsScreen` sheet. Watchlist remains dock-free and `MainActivity` keeps its `page == "News"` cold-restore guard so it **never auto-opens**.
- **On-demand fetch only:** Zero news calls on launch, `poll()`, widget refresh, or while collapsed. Add `MarketData.symbolNews(symbol)` (`v1/finance/search?q=$symbol` + Yahoo RSS fallback) with a 5-min in-memory cache (`max 12` symbols) fetched strictly when expanded; market-wide `NewsScreen` fetches `yahoo.news()` on open (5-min TTL).
- **Browser launch & tests:** Every headline calls existing `Context.openNews(url)` (`ACTION_VIEW` + `CATEGORY_BROWSABLE`, Activity-unwrapped, snackbar fallback). Added `detailNewsCollapsedByDefaultExpandsAndOpensBrowserIntent` verifying presence, collapsed default, `0` eager calls, expand + 1 fetch, `ACTION_VIEW + BROWSABLE` intent, and cache reuse on re-expand.

## 4. Exact Alarms & Reducing Widget Refresh Lateness (`round8e` §3)
- **No `USE_EXACT_ALARM`** (rejected by Google Play policy for non-clock/calendar apps). Declare optional **`SCHEDULE_EXACT_ALARM`** + `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` on `RefreshReceiver`.
- **Platform finding on `setWindow`:** On API 31+ (`targetSdk 35`), Android clamps `setWindow` to **`>= 10 minutes`** and freezes it in Doze — making it worse than `setAndAllowWhileIdle`.
- **Dual-tier design:**
  - **Exact permitted (`API < 31 || canScheduleExactAlarms()`):** `setExactAndAllowWhileIdle` (with `SecurityException` fallback) + **expedited** `QuoteWorker` (`RUN_AS_NON_EXPEDITED_WORK_REQUEST`) → **`+1–5 s`** awake lateness (`+1–9 m` Light Doze, `+9–15 m` Deep Doze).
  - **Exact not permitted (`API 31+`):** `setAndAllowWhileIdle` (Doze backstop) + **companion delayed `OneTimeWorkRequest`** (`JobScheduler` awake fast path, deduplicated by `refreshDue` & `lock`) + **expedited** `QuoteWorker` on alarm fire → **`+5–45 s`** typical awake lateness (vs `181 s` before).
- **Settings hint (API 31+):** Shown inside `WIDGET REFRESH` card below the dropdown **only** when `interval == Interval.One && !canScheduleExactAlarms()`, linking directly to `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` (`package:` URI) and re-checked on `ON_RESUME`.
- **Samsung battery guardrail:** Screen-off (`!PowerManager.isInteractive`) 5-minute floor in 1-minute mode cuts background wakeups/battery drain ~70–85% (avoiding Samsung Device Care auto-sleep) while `ACTION_SCREEN_ON` refreshes immediately on wake.
- **Tests:** `WidgetRefreshPolicyTest` (unit) + `SettingsDropdownTest` exact-alarm hint visibility & intent dispatch.
