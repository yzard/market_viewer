# Round 8g (D): Fold 8 Test Fixes — Crosshair vs. Last-Price Tag, P&L Sort Reset, Post-Swipe Chart Offset (+ 2×2 Scroll Note)

Delta spec for app `info.zhuoyin.marketviewer` **v0.1.9 (versionCode 10, unchanged)**, base `f497711`. Source: Zhuo's Fold 8 test of `f497711`, relayed by 幕僚长 on Dec 10 2026 at 4:17 AM ET (addendum 4). The Fold test **passed overall**.

Other round 8g docs: [round8g-pnl-open-date.md](round8g-pnl-open-date.md) (§3.4 sort rules are amended by §2 here), [round8g-lots-edit-table.md](round8g-lots-edit-table.md), [round8g-edit-table-entry-reorder-delete.md](round8g-edit-table-entry-reorder-delete.md), [round8g-2x2-fonts-spacing.md](round8g-2x2-fonts-spacing.md) (uses the Fold sizes logged here).

| # | Issue | Decision |
|---|---|---|
| 0 | 2×2 list scrolls inside the widget | **By design, no code change.** The adapter holds the whole watchlist, and 5 rows are visible. Page 1 fits the list viewport to the pixel. §0 gives the math and a regression test. |
| 1 | Crosshair price label overlaps the right-axis last-price tag (e.g. `132.82`) | **Hide** the last-price/reference tag (and the historical `Now` label) **while scrubbing**. The gutter then shows exactly one chip: the crosshair price chip. Not offset. |
| 2 | P&L sort can't be cleared | **Third tap on the same header restores the default** (`持仓市值 ▾`) and saves it. Rule: **inactive → ▴ → ▾ → default.** The default column itself toggles **▾ ⇄ ▴** only. |
| 3 | Chart briefly offset after a swipe (cover) | Three fixes in `TradeDayPager`/`DayChart`: **equal page heights** (fixed readout slot, `verticalAlignment = Top`), **`pageSpacing = 16.dp`**, and a **critically damped snap spring at `StiffnessMedium`** instead of the default `StiffnessMediumLow` tail. Settled-state invariants are tested. |

---

## 0. Note: Why the 2×2 List Scrolls

Fold logs: `rows=5` at **inner 257×217 dp** and **cover 272×234 dp**.

**Mechanism (`f497711`):**
- `WidgetRowSet.count = entries.size` = **every** watchlist ticker (`StockWidget.kt:322`).
- The `ListView` (`widget.xml`, `layout_weight=1`) shows `visibleRows = 5`. Rows 6…N are below the fold and reachable by scrolling. The 8c/8d scroll pill (`R.id.short_indicator`) appears exactly when `tickers.size > visibleRows` (`StockWidget.kt:246-249`).
- With the default 11-ticker watchlist, 6 rows are off-page. **This scrolling is intended.** Removing it would make tickers 6–11 unreachable from the 2×2.

**Page 1 fits exactly, so the scroll is not an overflow bug.** With `D` = divider px, `count = 5`, `extra` = remainder absorbed in padding (`rowPixels()`, `StockWidget.kt:72-82`):
```
list height     = px(h) − (px(top) + extra/2) − (px(bottom) + extra − extra/2) = available − extra = body + 4·D
Σ row heights   = Σ_{i=0..4} rows.height(i)  +  4 rules (row 5's rule is GONE)
                = (body + D·4·[even]) − D·4·[even]  +  4·D  = body + 4·D
```
`rows.height(i)` subtracts the even divider from the first four rows. `R.id.rule` adds `round(0.5dp)` = `D`, which is the same rounding as `rowPixels()`'s `D`. So **content = viewport, to the pixel**, and page 1 never scrolls by itself. On API 31+ (Fold 8), `setViewLayoutHeight` pins each row's height, so taller text cannot stretch a row. 8g's `fitsRow()` (2×2 doc §1.2) also keeps content ≤ row − 4 dp, so this holds on API 26–30 (`setMinimumHeight`) too.

**What can look like a fault:** a `RemoteViews` `ListView` has no snapping. After a fling, it can rest mid-row, with a partial row at the top and bottom. That is platform behaviour, and `RemoteViews` offers no snap API. The alternative (capping the adapter to 5 and dropping the scroll) loses access to the rest of the watchlist. **Recommendation: keep as is.** If Zhuo prefers "no scrolling", that is a product decision for a later round (for example a "+6" chip that opens the app).

**Regression test (add to `HostedWidgetTest`):** at 257×217 and 272×234 (and 168×162), with an 11-ticker watchlist:
- After `setSelection(0)`, `list.getChildAt(4).bottom == list.height − list.paddingBottom` (±1 px).
- `list.canScrollVertically(1) == true`.

With a **5**-ticker watchlist: `list.canScrollVertically(1) == false` and `canScrollVertically(-1) == false`.

---

## 1. Detail Chart: Crosshair Label vs. Last-Price Tag

### 1.1 Audit of `f497711`

- **Right gutter:** `DayChart` reserves `44 dp` (`width = size.width − 44.dp`), `CandleChart` reserves `48 dp`. Three things draw there:
  1. Grid price labels. Four per chart, suppressed within `19sp` (DayChart) / `16dp` (CandleChart) of the reference.
  2. **The reference tag:** `DayChart.kt:190-195`, a filled `p.elevated` rect `16 dp` tall with `formatPrice(reference)` in `p.text` 10 sp. Reference = previous close on today's page and that day's close on historical pages. On historical pages this is the `132.82`-style "last price" of the day. `CandleChart.kt:122-127` draws the `base` tag (1D only).
  3. On historical pages, the **`Now` / `现价`** label (`DayChart.kt:235-238`) at `y(liveMark)`.
- **Crosshair:** while scrubbing, `DayChart.kt:259` and `CandleChart.kt:145-148` draw only a **vertical** dashed line, clipped to the plot (`clipRect(right = width)`). The scrubbed values appear in `ChartReadout` above the canvas. `f497711` draws **no horizontal crosshair price label in the gutter**. So the overlap Zhuo saw is between the crosshair readout or value and a gutter tag near the same price, or between gutter elements at nearly the same level.
- **The implementer must first reproduce on device** (hold the crosshair near the reference level on the cover and the inner screen) and record which two elements touch, in the PR description. The end state below removes every combination, so the fix does not depend on which pair it was.

### 1.2 Normative Scrub-State Gutter

While a scrub is active (`selection != null` in DayChart, `selected != null` in CandleChart):

| Gutter element | Idle | **Scrubbing** |
|---|---|---|
| Grid price labels | shown | shown, but covered where the chip sits (the chip is opaque) |
| Reference/base **tag** (rect + price text) | shown | **hidden** |
| Reference **dashed line** across the plot | shown | **shown** (context stays) |
| Historical `Now`/`现价` label | shown | **hidden** (its dashed line stays) |
| **Crosshair price chip** (new) | — | **shown** at `y(price)`, where `price = candle?.close ?: sale?.price` (DayChart) / `bars[i].close` (CandleChart) |
| Horizontal crosshair line | — | dashed `0.75 dp` `p.secondary` across the plot at the same `y` (completes the crosshair; same style as the vertical line) |

**Crosshair chip:**
- Rect `x ∈ [width, size.width]`, height `16 dp`, `CornerRadius(4.dp)`. Fill **`p.text`** (white on dark, near-black on light). This inverts the reference tag (`p.elevated` + `p.text`), so the two are never confused.
- Text `formatPrice(price)`, `10 sp` SemiBold, color **`p.canvas`**, right-aligned at `size.width − 2.dp`, baseline `y + 3.dp`.
- `y` is clamped to `[8.dp, pane − 8.dp]`, so the chip never enters the volume pane or the time axis.
- No fade: it appears and disappears in the same frame as the vertical line. A scrub is direct manipulation, and animating the gutter would lag the finger. This also keeps the idle-frame budget at 0.

### 1.3 Why Hide, Not Offset

1. **A price axis must not lie.** Offsetting the reference tag up or down puts `132.82` at a y-position that is not 132.82, while the crosshair chip sits at its true price. With two numbers 1–2 rows apart on the same axis, the eye reads the offset tag as a level.
2. **The gutter is 44–48 dp wide and holds grid labels every quarter of the pane.** An offset tag would collide with a grid label or with the chip again when the crosshair crosses it, so it would need an iterative "dodge" layout that jitters as the finger moves.
3. **No information is lost.** The dashed reference line stays in the plot, the readout above shows the scrubbed OHLC, and the tag returns the instant the finger lifts. While scrubbing, the user is reading the crosshair, not the last price.
4. This matches the platform-familiar behaviour (stock apps replace the last-price tag with the crosshair tag while scrubbing).

### 1.4 Implementation Notes

- **DayChart:** the reference tag is drawn inside the cached `backdrop` (`ChartLayer` `Picture`, `DayChart.kt:165-233`), which is recorded once per size. **Move only the tag** (the `drawRect` + `label` at `DayChart.kt:193-194`) out of the backdrop into the live pass after `backdrop.draw(...)`, guarded by `if (selection == null)`. The dashed reference line stays in the backdrop. Gate the `Now` label (`DayChart.kt:235-238`) the same way. Draw the chip and horizontal line **after** the live clip block, outside `clipRect`, so the chip can sit in the gutter.
- **CandleChart:** guard the `base` tag (`CandleChart.kt:122-127`) with `if (selected == null)`. Draw the chip after the bars.
- **Testability:** compute the gutter tags in composition as a pure function and expose them through a debug semantics key:
  ```kotlin
  internal data class GutterTag(val kind: Kind, val text: String, val centerY: Float) { enum class Kind { REFERENCE, NOW, CROSSHAIR } }
  internal fun gutterTags(reference: Double?, liveMark: Double?, scrubPrice: Double?, y: (Double) -> Float, pane: Float, half: Float): List<GutterTag>
  internal val GutterTagsKey = SemanticsPropertyKey<List<GutterTag>>("GutterTags")
  ```
  `Modifier.semantics { this[GutterTagsKey] = tags }` on `dayChartCanvas` / a new `candleChartCanvas` tag. This is cheap. It updates only when the selection changes.

### 1.5 Tests

**Unit (`ChartGutterTest.kt`):**
1. `idleShowsReferenceTag`: `scrubPrice = null` → `[REFERENCE]` (+ `NOW` when `liveMark != null`).
2. `scrubHidesReferenceAndNow`: `scrubPrice = 132.80`, `reference = 132.82` → exactly `[CROSSHAIR "132.80"]`.
3. `chipClampedToPane`: a `scrubPrice` above the scale max → `centerY == half` (8 dp). Below the min → `pane − half`.
4. `noTwoTagsOverlap`: for random `(reference, liveMark, scrubPrice)`, every pair in the result has `|Δy| ≥ 16 dp`, or the result has ≤ 1 element while scrubbing.

**Instrumented (`ChartLayoutCapture.kt` / new `ChartCrosshairTest.kt`), at 345 and 1100 dp, zh and en:**
1. Long-press `dayChartCanvas` (500 ms, the `pageable` path) near the x where the price ≈ the reference, hold, then read `GutterTagsKey` → only `CROSSHAIR`. Release → `REFERENCE` back.
2. The same on a historical page (navigate with `‹`): `NOW` and `REFERENCE` are hidden while held.
3. CandleChart (`1M` range): press and hold → only `CROSSHAIR`.
4. `IdleRedrawTest`: 0 idle frames on the detail page after the scrub ends.

**Shots (`round8g/chart-r8g-*`, Dark; before = `f497711` build, after = 8g build, same gesture via `performTouchInput { down(); advanceEventTime(600); moveTo(x) }`, captured **with the finger still down**):**

| # | File | Width | Locale | Page |
|---:|---|---|---|---|
| 1–4 | `{before,after}-crosshair-today-cover-{zh,en}.png` | 345 | zh, en | Today 1D, crosshair at the reference level |
| 5–8 | `{before,after}-crosshair-today-inner-{zh,en}.png` | 1100 | zh, en | Same, inner two-pane |
| 9–12 | `{before,after}-crosshair-history-{cover,inner}-zh.png` | 345, 1100 | zh | Historical day (reference = that day's close, e.g. 132.82) |
| 13–14 | `{before,after}-crosshair-1m-cover-en.png` | 345 | en | CandleChart 1M |

---

## 2. P&L Table: Third Tap Restores the Default Sort

### 2.1 Rule (Deterministic)

Let the **effective default** be `D = (market_value, ▾)`, or `(symbol, ▴)` when `market_value` is hidden. This is the existing 8f §5.4 fallback.

| Current state | Tap on column `C` | Result |
|---|---|---|
| sorted by another column | `C` | `(C, ▴)`, first tap ascending (the universal 8f rule, unchanged) |
| `(C, ▴)`, `C ≠ D.column` | `C` | `(C, ▾)` |
| `(C, ▾)`, `C ≠ D.column` | `C` | **`D`** (default restored) |
| `(C, any)`, `C == D.column` | `C` | **toggle**: ▾ → ▴ → ▾ … |

So for every non-default column the cycle is **▴ → ▾ → default**. For **持仓市值**, the third tap rule would give a no-op ("restore default" = the state it is already in, the first state), so it **cycles ▾/▴ only**. Starting from the default `(持仓市值, ▾)`: tap → ▴, tap → ▾ (= default). Starting from another column: tap 持仓市值 → ▴ (inactive → ascending), tap → ▾ (= default), tap → ▴.

```kotlin
// PnlTablePrefs.kt — replaces sort(col)
fun defaultSort(): Pair<String, Boolean> =
    if (PnlColumn.MARKET_VALUE.id in hidden) PnlColumn.SYMBOL.id to true else PnlColumn.MARKET_VALUE.id to false

fun sort(col: PnlColumn): PnlTablePrefs {
    val (defaultColumn, defaultAscending) = defaultSort()
    return when {
        sortColumn != col.id -> copy(sortColumn = col.id, sortAscending = true)
        col.id == defaultColumn -> copy(sortAscending = !sortAscending)
        sortAscending -> copy(sortAscending = false)
        else -> copy(sortColumn = defaultColumn, sortAscending = defaultAscending)
    }
}
```

- **Persistence:** unchanged path. `updateTable { it.sort(col) }` → `updatePnlTable` → `normalized()` → `PnlTablePrefs.encode` (v2 always writes `sortColumn`/`sortAscending`, [round8g-pnl-open-date.md §4](round8g-pnl-open-date.md)). The restored default is stored explicitly (`"sortColumn":"market_value","sortAscending":false`), so it survives restarts.
- **Hidden default fallback:** with 持仓市值 hidden, a third tap restores `代码 ▴`, the same state `normalized()` would produce. `代码` is then the default column and toggles ▴/▾ only.
- **Hiding the sorted column** (8f §5.4) is unchanged. It still falls back to `D`.
- **8g open-date doc §3.4** stays valid. Add: "third tap restores 持仓市值 ▾". Its fixture assertions (first tap ▴ oldest first, second ▾) are unchanged.

### 2.2 Accessibility

- The header `clickable(role = Role.Button, onClickLabel = …)` announces the **next** action: `pnl_a11y_action_sort_asc` "升序排列" / "Sort ascending", `pnl_a11y_action_sort_desc` "降序排列" / "Sort descending", `pnl_a11y_action_sort_reset` "恢复默认排序（持仓市值降序）" / "Restore default sort (market value, descending)". Compute it with the same `when` as `sort()`.
- After a reset, announce `pnl_a11y_sort_reset_done` "已恢复默认排序" / "Default sort restored" (`announceForAccessibility`).

| Key | en | zh-CN |
|---|---|---|
| `pnl_a11y_action_sort_asc` | `Sort ascending` | `升序排列` |
| `pnl_a11y_action_sort_desc` | `Sort descending` | `降序排列` |
| `pnl_a11y_action_sort_reset` | `Restore default sort (%1$s, descending)` | `恢复默认排序（%1$s降序）` |
| `pnl_a11y_sort_reset_done` | `Default sort restored` | `已恢复默认排序` |

`%1$s` = the default column's label (`持仓市值` / `Mkt Value`, or `代码` / `Symbol` with "ascending" / "升序" when it falls back. Use a second string `pnl_a11y_action_sort_reset_symbol` for that case).

### 2.3 Tests

**Unit (`PnlTableTest.kt`, add):**
1. `thirdTapRestoresDefault`: from `PnlTablePrefs()`: `sort(TODAY_PCT)` → `(today_pct, ▴)`, → `(today_pct, ▾)`, → `== PnlTablePrefs()` (sort fields `market_value ▾`). Repeat for `SYMBOL`, `OPEN_DATE`, `YTD_PNL`.
2. `defaultColumnTogglesOnly`: from default: `sort(MARKET_VALUE)` ×4 → `▴, ▾, ▴, ▾`. From `(price, ▴)`: `sort(MARKET_VALUE)` → `(market_value, ▴)` → `▾` → `▴`.
3. `hiddenDefaultFallsBackToSymbol`: `hidden = {market_value}`. `sort(PRICE)` ×3 → `▴, ▾, (symbol, ▴)`. `sort(SYMBOL)` from `(symbol, ▴)` → `▾` → `▴`. `normalized()` leaves each result unchanged (idempotent).
4. `cycleIsDeterministic`: for every column and every starting state (`PnlColumn.entries` × {▴, ▾} × hidden ∈ {∅, {market_value}}), the result is fully determined by the table in §2.1. The table is encoded as test data.
5. `storePersistsResetAcrossReopen`: temp DataStore. `updatePnlTable { it.sort(PRICE) }` ×3 → the raw string contains `"sortColumn":"market_value"` and `"sortAscending":false`. Reopen → `state.pnlTable == PnlTablePrefs()` for the sort fields.

**Instrumented (`PnlTableDeviceTest.kt`, 345 zh + 1100 en):**
- `headerThirdTapRestoresDefault`:
  - Tap `pnlHeader_price` → `until { sortColumn == "price" && sortAscending }`.
  - Tap again → `▾`.
  - Tap again → `until { it.sortColumn == "market_value" && !it.sortAscending }`. The `▾` glyph is now on `pnlHeader_market_value`. The row order equals the default (VOO before NVDA).
  - `scenario.recreate()` → still default.
  - Shot `pnl-r8g-sort-reset-{cover|inner}-{zh|en}` (after the third tap).
- `marketValueHeaderTogglesOnly`: from default, 3 taps on `pnlHeader_market_value` → `▴, ▾, ▴`. It never ends in another column.
- TalkBack: `pnlHeader_price` in state ▾ has `onClickLabel` = `恢复默认排序…`.

---

## 3. Chart Offset Right After a Swipe (Cover)

### 3.1 Causes Found in `TradeDayPager.kt` / `DayChart.kt`

1. **Unequal page heights (cover-specific, from code).**
   - Page 0 (today) renders `ChartReadout`. Below 350 dp (cover 345) that is a **2-line `Column`** (`CandleChart.kt:43-45`, about 30 dp).
   - Historical pages render the one-line "vs close" `Row` (`DayChart.kt:66-72`, about 16 dp) until scrubbed. Then they switch to the 2-line `ChartReadout`.
   - `HorizontalPager` sizes itself to the tallest composed page (`beyondViewportPageCount = 1` keeps neighbours composed) and **centers** shorter pages vertically (default `verticalAlignment = CenterVertically`).
   - Result: during and right after a swipe between page 0 and 1, the historical chart is shifted about 7 dp down inside a taller slot. When composition moves on (page 0 leaves the window), the pager shrinks and everything below jumps.
   - On the inner screen the readout is a 22 dp `Row` vs a ~16 dp row, so the shift is about 3 dp and hardly visible. That fits "cover only".
   - Scrubbing a historical page also changes its header from 1 line to 2 lines, so the chart jumps under the finger.
2. **Long snap tail.** `PagerDefaults.flingBehavior(pager, snapPositionalThreshold = .25f)` uses the default `snapAnimationSpec = spring(stiffness = Spring.StiffnessMediumLow /* 400 */)`. A critically damped spring at ω = √400 = 20 rad/s needs about 450 ms to close a 900 px page to < 1 px. The last 150–250 ms are a few-pixel creep that reads as "the chart is offset, then settles".
3. **No page spacing.** Pages abut edge to edge. Mid-transition, the incoming chart's left plot edge sits flush against the outgoing chart's 44 dp right-axis gutter, and two charts read as one misaligned chart.

`reverseLayout = true` is correct (swipe right = older, 8e) and is **unchanged**. The gesture code (`DayChart` long-press scrub, `userScrollEnabled = !scrubbing`) is unchanged. It is not involved, because the offset appears without a scrub.

### 3.2 Fixes

```kotlin
// TradeDayPager.kt
HorizontalPager(pager, reverseLayout = true, beyondViewportPageCount = 1, userScrollEnabled = !scrubbing,
    pageSpacing = 16.dp,                                              // (3) visible gutter between days
    verticalAlignment = Alignment.Top,                                // (1) never center a shorter page
    flingBehavior = PagerDefaults.flingBehavior(pager,
        snapPositionalThreshold = .25f,                               // 8e, unchanged
        snapAnimationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,                       // (2) 1500: ω≈38.7 rad/s → ~230 ms to <1 px, no creep
            visibilityThreshold = Int.VisibilityThreshold.toFloat())),
    modifier = Modifier.fillMaxWidth().testTag("tradeDayPager")) { … }
```

```kotlin
// DayChart.kt — (1) one readout slot height for every page and both states (idle / scrubbing)
val twoLine = maxWidth < 350.dp || LocalDensity.current.fontScale >= 1.2f      // same predicate as ChartReadout
Box(Modifier.fillMaxWidth().height(if (twoLine) readoutTwoLine else 22.dp), contentAlignment = Alignment.CenterStart) {
    if (historical && candle == null) VsCloseRow(...) else ChartReadout(...)
}
// readoutTwoLine = 2 × line height of 11sp text, measured with rememberTextMeasurer (≈ 30dp at fontScale 1.0)
```

Wrap the readout in a `BoxWithConstraints` (or pass `maxWidth` from the chart's existing `BoxWithConstraints`) so the predicate matches `ChartReadout`'s own switch exactly. With every page the same height, `verticalAlignment = Top` is only a safety net.

### 3.3 Settled-State Invariants (Must Hold After Every Swipe)

1. `pager.currentPageOffsetFraction == 0f` (±0.001) once `!pager.isScrollInProgress`.
2. `bounds("dayChartCanvas" of current page).left == bounds("tradeDayPager").left` (±1 px), and `.width == pager width` (±1 px).
3. The canvas `top` is **identical on every page** (±1 px), and the pager height does not change across pages or when a scrub starts or ends.
4. The page indicator dot and the title match `currentPage`.

### 3.4 Tests

**Instrumented (`ChartFrameProbe.kt` pattern; `TradeDayPagerTest.kt`, 345 dp **and** 1100 dp, en):**
1. `swipeSettlesExactly`: swipe right (older) with `swipeRight(durationMillis = 120)` → `waitForIdle` → invariants 1–4. Swipe left back → invariants again. Repeat with a slow drag of 30 % width (below threshold → snaps back, page unchanged, invariants hold).
2. `pageHeightsEqual`: for pages 0..5 (navigate with `‹`), record the pager height and canvas top → all equal. Long-press scrub on page 2 → the canvas top is unchanged while held.
3. `settleDurationBounded`: `ui.mainClock.autoAdvance = false`, perform a fling, then step frames → `isScrollInProgress == false` within **≤ 320 ms** of finger up (default spec: about 450–500 ms), and during the last 100 ms of motion the offset is monotonic (no overshoot: `DampingRatioNoBouncy`).
4. Existing 8e tests (`chartLongPressAndDragScrubsWithoutPaging`, swipe paging tests in `Round8DeviceTest`) must pass unchanged.

**Frame captures (cover 345 and inner 1100, Dark, en; `ui.mainClock.autoAdvance = false`, `onRoot().captureToImage()`):**

| # | File | Moment |
|---:|---|---|
| 1–2 | `{before,after}-swipe-mid-cover.png` | 50 % through a swipe from page 0 → 1 (`advanceTimeBy` until `|offsetFraction| ≈ 0.5`): **after** shows a 16 dp gap between the two days and both charts top-aligned |
| 3–4 | `{before,after}-swipe-tail-cover.png` | 200 ms after finger up: **before** still a few px off; **after** settled |
| 5–6 | `{before,after}-swipe-settled-cover.png` | Settled on page 1: chart flush left, same top as page 0 |
| 7–8 | `{before,after}-swipe-mid-inner.png` / `…-settled-inner.png` | Same at 1100 dp |
| 9 | `after-scrub-history-cover.png` | Historical page with the crosshair held: readout 2 lines, chart did not move |

Also capture the same swipe on the **Fold 8 cover** with screen recording (`adb shell screenrecord --bit-rate 20M`) before and after, and keep both MP4s with the shots.

---

## 4. Implementation Checklist

1. `PnlTablePrefs.sort()` + `defaultSort()`, header `onClickLabel`, 4–5 strings (§2).
2. `DayChart.kt`: move the reference tag and `Now` label out of the backdrop into a `selection == null` live pass; crosshair chip + horizontal line; `GutterTagsKey` semantics; fixed readout slot (§1.4, §3.2).
3. `CandleChart.kt`: guard the `base` tag; crosshair chip + horizontal line; `candleChartCanvas` test tag + `GutterTagsKey`.
4. `TradeDayPager.kt`: `pageSpacing`, `verticalAlignment = Top`, snap spring (§3.2).
5. `HostedWidgetTest`: the §0 scroll and fit regression test.
6. Tests and shots as listed. Version stays 0.1.9 (10).
