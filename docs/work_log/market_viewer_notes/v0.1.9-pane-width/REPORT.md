# Round 8k — Inner Watchlist Pane Width Report

- **Repository:** `/home/zyin/dev/market_viewer` (local `main`, not pushed)
- **Version:** `0.1.9` (`versionCode = 10`, unchanged)
- **Base:** `1467bcd` (round 8j)
- **Commits:**
  1. `1784cb3` — `Add round 8k pane-width investigation and design`
  2. `eeac0c7` — `Narrow the inner-screen watchlist pane and keep rows complete`
  3. `a9cb935` — `Add round 8k pane-width verification evidence`
- **Design option:** Option A (exact dollar values on the position line; no abbreviated money).
- **APK:** `dist/android/debug/market-viewer-0.1.9-debug.apk`
  - Size: `13,133,695` bytes
  - SHA-256: `f809cd2fcb9c7da3aa286ca9247a6d17523300bf69368fdefcb5171877f71875`

---

## 1. Measured Left-Pane Widths (Before vs After)

Measured directly on the Pixel 6 API 35 Docker emulator (`420 dpi`, `density = 2.625`) with the GOOGL 18,360-share (`$5,736,582`) + BKNG (`$5234.56`, `-12.35%`) + NVDA (`100 sh`) + BRK-B fixture.

| Config | Window (dp) | Screen px | Lang | fontScale | Before (dp / px / %) | After (dp / px / %) | Delta | After Sparkline |
| --- | --- | ---: | --- | ---: | --- | --- | --- | ---: |
| Inner portrait (emulator) | 840×1100 | 2205 | zh | 1.0 | 324.19 dp / 851 px / **38.59%** | **256.00 dp** / 672 px / **30.48%** | −68.19 dp (−8.11 pp) | 28 dp |
| Inner portrait (emulator) | 840×1100 | 2205 | en | 1.0 | 324.19 dp / 851 px / **38.59%** | **264.00 dp** / 693 px / **31.43%** | −60.19 dp (−7.16 pp) | 33 dp |
| Inner landscape (emulator) | 1100×840 | 2888 | zh | 1.0 | 360.00 dp / 945 px / **32.72%** | **300.19 dp** / 788 px / **27.29%** | −59.81 dp (−5.43 pp) | 60 dp |
| Inner landscape (emulator) | 1100×840 | 2888 | en | 1.0 | 360.00 dp / 945 px / **32.72%** | **300.19 dp** / 788 px / **27.29%** | −59.81 dp (−5.43 pp) | 60 dp |
| Fold 8 portrait (420 dpi) | 704×932 | 1848 | zh | 1.0 | 304.00 dp / 798 px / **43.18%** | **256.00 dp** / 672 px / **36.36%** | −48.00 dp (−6.82 pp) | 28 dp |
| Fold 8 portrait (420 dpi) | 704×932 | 1848 | en | 1.0 | 304.00 dp / 798 px / **43.18%** | **264.00 dp** / 693 px / **37.50%** | −40.00 dp (−5.68 pp) | 33 dp |
| Fold 8 landscape (420 dpi) | 932×704 | 2447 | zh | 1.0 | 324.19 dp / 851 px / **34.78%** | **280.00 dp** / 735 px / **30.04%** | −44.19 dp (−4.74 pp) | 52 dp |
| Fold 8 landscape (420 dpi) | 932×704 | 2447 | en | 1.0 | 324.19 dp / 851 px / **34.78%** | **280.00 dp** / 735 px / **30.04%** | −44.19 dp (−4.74 pp) | 49 dp |
| Inner portrait (fs 1.3) | 840×1100 | 2205 | zh | 1.3 | — (after-only) | **320.00 dp** / 840 px / **38.10%** | — | 57 dp |
| Inner portrait (fs 1.3) | 840×1100 | 2205 | en | 1.3 | — (after-only) | **328.00 dp** / 861 px / **39.05%** | — | 60 dp |
| Inner landscape (fs 1.3) | 1100×840 | 2888 | zh | 1.3 | — (after-only) | **320.00 dp** / 840 px / **29.09%** | — | 57 dp |
| Inner landscape (fs 1.3) | 1100×840 | 2888 | en | 1.3 | — (after-only) | **328.00 dp** / 861 px / **29.81%** | — | 60 dp |
| Cover list (regression) | 345×840 | 906 | zh/en | 1.0 | — (unchanged) | **345.14 dp** / 906 px / **100.00%** | 0 dp | 60 dp |

Every inner-screen configuration at `fontScale = 1.0` is strictly narrower than before (`−40` to `−68 dp`, `−4.74` to `−8.11 pp`), giving the freed space directly to the right pane (Detail, P&L, and Edit Positions). In `portrait` (`840×1100`), the right detail pane grows from `515 dp` to `583 dp` (`zh`) / `575 dp` (`en`), crossing the `560 dp` inline hero-price threshold so price and daily delta sit on one line and the chart/stats/position card sit higher above the fold.

### Device-measured `SidebarNeeds` (`PaneWidthFormulaDeviceTest`)

| fontScale | Lang | `symbolLine` (dp) | `price` (dp) | `change` (dp) | `line` (dp) | 840 (`w`/`spark`) | 1100 (`w`/`spark`) | 704 (`w`/`spark`) | 932 (`w`/`spark`) |
| ---: | --- | ---: | ---: | ---: | ---: | --- | --- | --- | --- |
| 1.0 | zh | 107.95 | 59.43 | 49.52 | 253.33 | 256 / 28 | 300 / 60 | 256 / 28 | 280 / 52 |
| 1.0 | en | 110.62 | 59.43 | 49.52 | 256.38 | 264 / 33 | 300 / 60 | 264 / 33 | 280 / 49 |
| 1.3 | zh | 131.19 | 73.90 | 66.29 | 318.86 | 320 / 57 | 320 / 57 | 316 / 53 | 320 / 57 |
| 1.3 | en | 135.38 | 73.90 | 66.29 | 323.05 | 328 / 60 | 328 / 60 | 316 / 49 | 328 / 60 |

---

## 2. Test Results

- **Unit tests (`./build_android.sh verify`):** `174 / 174` passed (`0` failed, `0` skipped).
  - Updated `WatchlistLayoutTest#windowBoundsAndFoldPostureSelectSidebarWidth` with all new `sidebarWidth` base tiers (248–300 dp) and added `WatchlistLayoutTest#sidebarRowGrowsOnlyForMeasuredContent`.
- **Connected Android tests (`./build_android.sh instrumented-test`):** `84 / 84` passed (`0` failed, `0` skipped) on Pixel 6 API 35 Docker emulator.
  - `PaneWidthDeviceTest`: `3 / 3` passed (`leftPaneWidthMatchesDesign`, `rowsShowEverythingButTheName` including points mode `-737.44` / `+7.25`, `rightPaneShowsDetailPnlAndPositions`).
  - `PaneWidthFormulaDeviceTest`: `1 / 1` passed (device `sidebarNeeds` + `sidebarRow` verification and September 30 `"MMM d"` header date fallback at `248 dp`).
  - Existing adaptive/layout/navigation/P&L/split/widget suites (`AdaptiveWatchlistTest`, `RefreshNavigationDeviceTest`, `PnlTableDeviceTest`, `PnlResortDeviceTest`, `LotTableDeviceTest`, `Round8DeviceTest`, etc.): all passed with zero regressions.
- **Separate instrumentation checks:** `3 / 3` passed:
  - Exact alarm access: `1 / 1`
  - Idle redraw: `1 / 1` (`0` frames rendered across all 6 screens over 8000 ms each: `list`, `detail`, `detail-after-scrub`, `detail-expanded`, `pnl`, `positions`)
  - Chinese system locale (`zh-CN`): `1 / 1`
- **Android Lint:** `0` errors, `84` warnings (unchanged from round 8j).

---

## 3. Row & Layout Changes Made

1. **`WatchlistLayout.kt`:** Replaced fixed 264/304/324/360 dp tiers in `sidebarWidth()` with `round4(0.30 * W).coerceIn(248, 300)` (single-pane rules and 480 dp height guard unchanged). Added `SidebarNeeds`, `SidebarRow`, and `sidebarRow()` (rounding required content up to 8 dp, capping at `max(base, floor(0.45 * W))`, computing sparkline from leftover space `>= 28 dp` capped at `60 dp`, preserving hinge-snap `forced` override).
2. **`StockList.kt`:**
   - Added `widthTemplate()` and `sidebarNeeds(state)` using `TextMeasurer` with tabular digits (`tnum`) so the pane never jitters on price ticks.
   - Added sidebar-only header date fallback (`MMMM d` → `MMM d` when `16 + width > paneWidth - 108`) with tags `listDate` and `listActions`.
   - Updated `StockRow` (sidebar only, `geometry != null`; cover `geometry == null` untouched): sparkline sized from `geometry.sparkline` and omitted (no gap) when `0`; right column sized from `geometry.right` (`>= 72 dp`, badge `right - 4 dp`); position line split into non-shrinking `rowPosShares`, `weight(1f)` `rowPosValue`, `8 dp` Spacer, and non-shrinking `rowPosGain`; scaled sidebar row/sub-row vertical height when `fontScale > 1.0`; added row/element test tags (`stockRow_*`, `rowSymbol_*`, `rowShares_*`, `rowName_*`, `rowSpark_*`, `rowRight_*`, `rowPrice_*`, `rowChange_*`, `rowChangeText_*`, `rowPos*_*`, `rowSession*_*`).
   - Made `StockList` `internal` to accept `internal data class SidebarRow?` cleanly without exposing internal types publicly.
3. **`MainActivity.kt`:** Computed `sidebarNeeds` (only when `wide`) and `sidebarRow`, passed `row.width` and `row.takeIf { wide }` to `StockList`, and added `watchlistPane` and `rightPane` test tags (placed after `padding(start = sidebar + gutter)` and omitted on covered detail behind P&L/Positions so `rightPane` unambiguously targets the active right pane).
4. **Untouched:** Cover single-pane layout paths, home-screen widgets (`StockWidget.kt`, `WidgetFit.kt`), split handling, P&L sorting, hinge snap, and version (`0.1.9` / `versionCode = 10`).

---

## 4. Deviations from Design (`claude-design.md`)

1. **Device-measured `zh` width constants (`256 dp` / `320 dp` vs offline estimate `264 dp` / `328 dp`):** On real Pixel 6 API 35 Roboto + Noto Sans CJK, the `zh` position line measured `253.33 dp` at `fs 1.0` and `318.86 dp` at `fs 1.3`, so the unchanged `roundUp8` formula produces `256 dp` (portrait/Fold portrait) and `320 dp` (fs 1.3) — one 8 dp step narrower than the offline fontTools estimate (and `en` matches `264 dp` / `328 dp` exactly). Per design §4.2 and §6, the formula was kept verbatim and the test's expected constants were updated to match device metrics (`256/264`, `320/328`, and sparklines `28/33`, `52/49`, `57/60`).
2. **Sidebar row & sub-row height scaling at `fontScale > 1.0`:** Running `PaneWidthDeviceTest` at `fontScale = 1.3` caught vertical clipping (`h=47 px < mpH=54 px`) of `盘后` inside the pre-existing fixed `18.dp` sub-row. In `StockRow` when `geometry != null`, row height, bottom padding, and sub-row `heightIn(min = 18.dp * scale)` now scale by `fontScale.coerceAtLeast(1f)`. This leaves `fontScale = 1.0` and cover (`geometry == null`) 100% unchanged while eliminating vertical clipping at `fontScale = 1.3`.
3. **Extended-print width guard in `sidebarNeeds`:** In addition to measuring `q.price` and `"+00.00%"` for the session line, `sidebarNeeds` takes `maxOf` with `q.print?.price` and `q.print?.percentFrom(q)` when an extended print is present. Identical for normal quotes, while preventing overflow if an extended print crosses a digit boundary.
4. **Test split for base-commit `before` compilation:** `PaneWidthFormulaDeviceTest.kt` was separated from `PaneWidthDeviceTest.kt` so `PaneWidthDeviceTest.kt` references only base (`1467bcd`) symbols plus plain string test tags and compiles unmodified in the throw-away `1467bcd` worktree, while `PaneWidthFormulaDeviceTest.kt` directly invokes `sidebarNeeds()` and `sidebarRow()` and verifies the September 30 `"MMM d"` fallback at `248 dp`.
5. **Compose 1.7 `TextLayoutResult.hasVisualOverflow` quirk on non-`fillMaxWidth()` `Text`:** In Compose 1.7, single-line `Text(..., overflow = TextOverflow.Ellipsis)` without `fillMaxWidth()` sets `multiParagraph.width = constraints.maxWidth` while shrinking `size.width` to the tight text width, causing `didOverflowWidth` (`size.width < multiParagraph.width`) to return `true` even with >100 px spare width. `PaneWidthDeviceTest#assertFullText` therefore verifies `!didOverflowHeight`, `!isLineEllipsized(0)`, `getLineEnd(0, visibleEnd = true) == expected.length`, `getLineRight(0) <= size.width + 0.5f`, and `size.width <= layoutInput.constraints.maxWidth` — strictly checking zero ellipsis, zero character truncation, and zero horizontal or vertical clipping.
