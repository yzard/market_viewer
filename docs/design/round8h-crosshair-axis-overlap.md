# Round 8h: Crosshair Label vs. Right-Axis Tick Labels, Merged-Lots Evidence Image

Delta spec for app `info.zhuoyin.marketviewer` **v0.1.9 (versionCode 10, unchanged)**, base **`53aba5d`** (round 8g). Source: Zhuo's review of the 8g after-shots, relayed by 幕僚长 on Dec 10 2026.

Related docs: [round8g-chart-sort-fixes.md](round8g-chart-sort-fixes.md) §1 (crosshair chip, `GutterTag`, why the reference tag is hidden and not offset). [round8g-lots-edit-table.md](round8g-lots-edit-table.md) §6.2 (edit-table date formats).

| # | Issue | Decision |
|---|---|---|
| 1 | While the crosshair is held, the crosshair price chip (`139.31`) covers the gray right-axis tick label (`138.20`) | **Hide every axis tick label whose box (inflated by 2 dp) intersects a visible gutter tag box.** The chip stays at its true price. Tick labels move out of the cached backdrop into the live draw pass. Grid lines stay in the backdrop. One pure function decides tick visibility. Drawing and semantics both use its result. |
| 2 | Evidence image for the merged NVDA row | **No app change.** Compose 4 annotated images from the 8g captures (or fresh captures of the same fixture) with the script in `docs/design/mockups/round8h/`. |
| 3 | Edit table uses zh `yy/MM/dd`, P&L uses `yyyy/MM/dd` | **Out of scope. Do not change.** This is by design ([round8g-lots-edit-table.md §6.2](round8g-lots-edit-table.md), table row "持仓日期"). |

Constraints: no version bump. No change to chart data, scale, colors, chip style, or gesture handling. Idle frames on the detail page stay at **0** (`IdleRedrawTest`).

---

## 1. Crosshair Chip vs. Right-Axis Tick Labels

### 1.1 Audit of `53aba5d`

Evidence: `~/market_viewer_notes/v0.1.9-pnl-opendate/shots/chart-r8g-after-crosshair-today-cover-zh.png`. The white chip `139.31` covers the top half of the gray tick `138.20`.

Three kinds of item are drawn in the right gutter:

| Item | DayChart (`DayChart.kt`) | CandleChart (`CandleChart.kt`) |
|---|---|---|
| Gutter width | `44.dp` (`width = size.width − 44.dp`, line 190) | `48.dp` (line 106) |
| **Axis tick labels** (4 levels, `i in 0..3`, `value = mid + span·(0.5 − i/3)`) | Drawn **inside the cached backdrop** `Picture` (lines 249–254). 10 sp, `Typeface.DEFAULT`, `p.secondary`, `Align.RIGHT` at `x = size.width`, **baseline = `level`** (text sits above the grid line). Skipped when `abs(y(reference) − level) ≤ 19.sp`. | Drawn every frame (lines 132–137). 11 sp, `Typeface.DEFAULT`, `p.secondary`, `Align.RIGHT` at `size.width`, **baseline = `level + textSize/3`** (text is roughly centred on the line). Skipped when `abs(level − y(base)) < 16.dp`. |
| `y()` | `pane/2 − ((price − mid)/span)·(pane − 48.dp)`. Top tick at `24.dp`, bottom tick at `pane − 24.dp`. | `pane/2 − ((value − mid)/span)·(pane − 16.dp)`. Top tick at `8.dp`, bottom tick at `pane − 8.dp`. |
| Gutter tags | From `gutterTags()` (lines 103–119, drawn 334–349): `REFERENCE`, `NOW`, `CROSSHAIR`. | `tags` are computed (lines 72–87) and exposed in semantics, but the **chip is drawn separately** (lines 169–184) and the `base` tag is drawn separately (lines 144–151). |

Root cause: 8g hid the reference tag and `Now` while scrubbing (8g §1.2), but **no rule hides the axis tick labels**. In DayChart the tick labels are in the backdrop `Picture`, which is re-recorded only when the size changes (`ChartLayer.draw`, lines 395–404). So they cannot react to the scrub state. CandleChart has the same overlap: its ticks are drawn every frame, but nothing checks them against the chip.

**Scope check:**
- The **1D chart is always `DayChart`**, today and historical pages (`TradeDayPager.kt:73, 93`). It draws 5 m / 15 m bars plus Nasdaq overnight last-sale points. `CandleChart` draws 1W, 1M, 3M, 1Y, 5Y. It also draws 1D for provider-calendar venues with no `schedule` (`StockDetail.kt:292–294`), where `base` can be non-null.
- **There is no 1-minute chart in the app** (`ChartRange` intervals: 5m, 30m, 1d, 1d, 1wk, 1mo). Watchlist sparklines and widgets have no crosshair. So the fix covers exactly **DayChart and CandleChart**.

### 1.2 Decision: Hide Colliding Ticks (Not Move the Chip)

**Rule.** At every frame, a right-axis tick label is drawn **if and only if** its text box, inflated by **2 dp** on every side, does **not** intersect the box of any gutter tag in the current tag list. While scrubbing, the tag list is exactly `[CROSSHAIR]` (8g). While idle, it is `[REFERENCE]`, `[REFERENCE, NOW]`, or `[]`.

Why this approach, and not "place the chip where it cannot collide":
1. **The chip must sit at its true price.** 8g §1.3 already rejects offsetting the reference tag because the price axis must not lie. The same argument applies to the chip. If it is pushed above or below a tick, it reads as a different price on the axis.
2. **A dodging chip jitters.** The gutter is only 44 to 48 dp wide, with 4 ticks. As the finger moves, a dodging chip would jump between "above the tick" and "below the tick". A hidden tick only disappears and comes back. That is the standard behaviour of trading charts: the crosshair label replaces the axis labels under it.
3. **Nothing is lost.** The hidden tick's grid line stays in the plot. The chip shows a more precise price at almost the same y. The tick comes back as soon as the chip moves away or the finger lifts.
4. **One rule covers every case.** The same intersection test replaces the two ad-hoc reference rules (`19.sp` in DayChart, `16.dp` in CandleChart). It also fixes a latent idle overlap between a historical `Now` / `现价` label and a tick.

**Behaviour changes, stated explicitly:**
- While scrubbing, a tick near the **reference** level comes back if it does not collide with the chip, because the reference tag is hidden (8g). This is intended: the axis is complete while scrubbing.
- While idle, the set of hidden ticks near the reference can differ slightly from `53aba5d`, because the box rule is asymmetric (text sits above the baseline). This is intended and must be visible in no more than one tick per chart.
- No animation. Ticks hide and show in the same frame as the chip moves (8g §1.2, "no fade": the scrub is direct manipulation).

### 1.3 Geometry (Normative)

All values are canvas pixels, origin at the top-left of the chart `Canvas` (`dayChartCanvas` / `candleChartCanvas`). `right = canvas width`. `gutterLeft = right − 44.dp` (DayChart) or `right − 48.dp` (CandleChart). `pane` is the bottom of the price pane, as in the current code. `half = 8.dp`. `margin = 2.dp`.

**Text box of a label.** Use the **font metrics** of the paint, not the glyph bounds. The box must not depend on which digits are shown, otherwise ticks would flicker as the price changes.
```
box(text, baseline, alignRightAt = right, paint) =
    Rect(left   = right − paint.measureText(text),
         top    = baseline + paint.fontMetrics.ascent,    // ascent is negative
         right  = right,
         bottom = baseline + paint.fontMetrics.descent)
```
Reference values for Roboto (`Typeface.DEFAULT`): `ascent ≈ −0.928 × textSize`, `descent ≈ 0.244 × textSize`. At 10 sp and font scale 1: ascent ≈ −9.3 dp, descent ≈ 2.4 dp. Always read the real values from `Paint.getFontMetrics()` at run time. The numbers here are only for checking.

**Tick label box:**

| Chart | Paint | Baseline |
|---|---|---|
| DayChart | 10 sp, `Typeface.DEFAULT` | `level = y(value)` |
| CandleChart | 11 sp, `Typeface.DEFAULT` | `level + textSize/3` (`textSize` = 11 sp in px) |

**Gutter tag box** (`GutterTag.bounds`):

| Kind | Box |
|---|---|
| `CROSSHAIR` | `Rect(gutterLeft, centerY − half, right, centerY + half)`. This is the drawn chip rect. |
| `REFERENCE` | `Rect(gutterLeft, centerY − half, right, centerY + half)`. This is the drawn tag rect (DayChart `drawRect`, CandleChart `drawRoundRect`). |
| `NOW` | `box(nowLabel, baseline = centerY − 2.dp, paint = 10 sp DEFAULT)`. |

`centerY` is the **clamped** y that is already in `GutterTag` (`[half, pane − half]`). The box therefore always matches what is drawn, including at the top and bottom of the pane.

**Visibility:**
```
tick.visible = tags.none { tag -> tick.bounds.inflate(margin).overlaps(tag.bounds) }
```
`Rect.overlaps` from `androidx.compose.ui.geometry` is strict (edges that only touch do not overlap). All tick boxes are inside the gutter horizontally (the widest label, e.g. `1234.56` at 11 sp ≈ 38 dp, is narrower than 44 dp), so in practice the test is vertical. Keep the full 2-D test anyway, so the rule stays correct if the gutter or the font size changes.

**Worked example (DayChart, 10 sp, font scale 1).** The tick box inflated by 2 dp is `[L − 11.3, L + 4.4]` (L = tick baseline). The chip is `[c − 8, c + 8]`. They overlap when `L − 19.3 < c < L + 12.4`. In the evidence shot (720 px for 345 dp, about 2.09 px/dp), the chip center is about 13 dp above the baseline of `138.20`, so `138.20` is hidden. The `142.06` tick (about 44 dp higher) stays visible.

**Top and bottom of the pane.** No special case. The chip is clamped to `[half, pane − half]`, so its box is `[0, 16.dp]` at the top and `[pane − 16.dp, pane]` at the bottom. The same rule then hides the top tick (DayChart: tick box ≈ `[12.7, 28.4] dp`, CandleChart: ≈ `[−0.5, 16.4] dp`) or the bottom tick. The chip never enters the volume pane or the time axis (8g), so it is never tested against the `Vol` label or the time labels.

**Two ticks at once.** The hide window is about 31.7 dp wide (DayChart, `L − 19.3 … L + 12.4`) or about 33 dp (CandleChart). The DayChart tick spacing on the cover is about 44 dp (8g shot), so at most one tick is hidden at a time on cover and inner. If a shorter pane (e.g. large font scale, landscape) makes the chip touch two tick boxes, both are hidden. This is allowed.

### 1.4 Code Shape

Add to `DayChart.kt`, next to `gutterTags`. Everything is pure and runs in JVM unit tests (no Robolectric in this project: pass metrics and measurement in as values).

```kotlin
import androidx.compose.ui.geometry.Rect

internal data class GutterTag(val kind: Kind, val text: String, val centerY: Float, val bounds: Rect = Rect.Zero) {
    enum class Kind { REFERENCE, NOW, CROSSHAIR }
}

/** Font metrics + width measurement for one label style. ascent < 0. */
internal class LabelMetrics(val ascent: Float, val descent: Float, val measure: (String) -> Float) {
    companion object {
        fun of(paint: android.graphics.Paint) = paint.fontMetrics.let { m -> LabelMetrics(m.ascent, m.descent) { paint.measureText(it) } }
    }
}

internal data class AxisTick(val value: Double, val text: String, val baseline: Float, val bounds: Rect, val visible: Boolean)
internal val AxisTicksKey = SemanticsPropertyKey<List<AxisTick>>("AxisTicks")

internal fun labelBox(text: String, baseline: Float, right: Float, m: LabelMetrics) =
    Rect(right - m.measure(text), baseline + m.ascent, right, baseline + m.descent)

/** Adds `bounds` to every tag (geometry in §1.3). */
internal fun withBounds(tags: List<GutterTag>, gutterLeft: Float, right: Float, half: Float,
                        nowOffset: Float /* 2.dp */, now: LabelMetrics): List<GutterTag> =
    tags.map { t -> t.copy(bounds = when (t.kind) {
        GutterTag.Kind.NOW -> labelBox(t.text, t.centerY - nowOffset, right, now)
        else -> Rect(gutterLeft, t.centerY - half, right, t.centerY + half)
    }) }

internal fun axisTicks(values: List<Double>, y: (Double) -> Float, baselineShift: Float /* DayChart 0, CandleChart textSize/3 */,
                       right: Float, m: LabelMetrics, tags: List<GutterTag>, margin: Float): List<AxisTick> =
    values.map { v ->
        val text = formatPrice(v)
        val baseline = y(v) + baselineShift
        val box = labelBox(text, baseline, right, m)
        AxisTick(v, text, baseline, box, tags.none { box.inflate(margin).overlaps(it.bounds) })
    }
```

**Composition (both charts).**
- Both charts need the canvas width in composition. DayChart: use the `maxWidth` of the `BoxWithConstraints` that already wraps the `Canvas` (line 140): `right = maxWidth.toPx()`. CandleChart: wrap the `Canvas` in `BoxWithConstraints(Modifier.fillMaxWidth())` and do the same. (The canvas is `fillMaxWidth()`, so `size.width == right`.)
- Paints: `val tickPaint = remember(density) { Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = with(density) { 10.sp.toPx() } } }` (CandleChart: 11 sp). `nowPaint` the same at 10 sp. `density` includes the font scale, so a font-scale change re-creates them.
- `val tags = remember(...) { withBounds(gutterTags(...), ...) }`. Add `right` to the keys.
- `val ticks = remember(prices != null, mid, span, total, volume, density, right, tags) { if (no prices) emptyList() else axisTicks((0..3).map { mid + span*(.5 - it/3.0) }, y, shift, right, LabelMetrics.of(tickPaint), tags, 2.dp.toPx()) }`. `y` must be the same formula as the draw pass. CandleChart has no `prices == null` case, since `bars` is non-empty.
- Semantics on the canvas: `this[GutterTagsKey] = tags; this[AxisTicksKey] = ticks`.
- **Delete** the old reference-distance checks (`abs(y(reference)−level) > 19.sp` and `abs(level − y(base)) >= 16.dp`). The `REFERENCE` tag box replaces them.

`tags` and `ticks` change only when `selection` / `selected` changes, which already causes a recomposition in 8g. The extra cost is 4 `measureText` calls per change. No new state is added, so idle frames stay at 0.

**Draw pass, DayChart:**
1. In the backdrop (lines 249–254), keep the grid lines. **Remove the `label(formatPrice(value) …)` call.** The backdrop no longer depends on the scrub state or on the reference, so its cache stays valid for the whole scrub.
2. After `backdrop.draw(...)` and before the gutter tags loop (line 334), draw the ticks from the precomputed list:
   ```kotlin
   for (t in ticks) if (t.visible) label(t.text, size.width, t.baseline, p.secondary, 10, Paint.Align.RIGHT)
   ```
   Draw them **before** the tags, so that if a rounding difference ever leaves one pixel of overlap, the opaque chip or tag is on top.
3. Draw order in the gutter: ticks → tags (`REFERENCE` / `NOW` / `CROSSHAIR`). The tags loop itself does not change.

**Draw pass, CandleChart:**
1. In the `for (i in 0..3)` loop (lines 132–143), keep the grid line, the vertical dashed line and the time-axis label. Remove the price `label(...)` call.
2. After the bars, draw `for (t in ticks) if (t.visible) label(t.text, size.width, t.baseline, Paint.Align.RIGHT)` with the 11 sp secondary paint.
3. Draw the `base` tag and the crosshair chip **from `tags`**, not from separate code, so drawing and semantics cannot drift: `REFERENCE` → the current `drawRoundRect(p.elevated …)` + `formatPrice(base)` label. `CROSSHAIR` → the current chip code (lines 174–180) with `chipY = tag.centerY`. Remove the `if (selected == null)` guard on the base tag. `gutterTags` already drops `REFERENCE` while scrubbing.

**Single source of truth:** the draw pass must not recompute visibility or positions. It reads `ticks` and `tags` only. This guarantees that the semantics checked by the tests is what is on screen.

### 1.5 Tests

**Unit, add to `tests/android/unit/ChartGutterTest.kt`.** Use fixed metrics at density 1 (1 px = 1 dp = 1 sp), so the test does not depend on a device. DayChart: `LabelMetrics(ascent = −9.28f, descent = 2.44f) { it.length * 5.6f }`, shift `0f`. CandleChart: `LabelMetrics(ascent = −10.2f, descent = 2.69f) { it.length * 6.2f }`, shift `11f / 3`. `pane = 300f`, total geometry as in each chart (`pad` 48 / 16), `right = 345f`, gutter 44 / 48, `half = 8f`, `margin = 2f`.

| ID | Test | Assertion |
|---|---|---|
| U1 | `crosshairNeverOverlapsVisibleTick_day` | For each of the 4 tick values `v`, scrub at `v`, `v ± 0.25·step`, `v ± 0.5·step` (between ticks), `v ± δ` where `δ` moves the chip center by 1 px, 9 px, 12 px, 13 px, 19 px, 20 px. Also scrub above the scale max and below the min (chip clamped to top / bottom). For every case: every `visible` tick's `bounds.inflate(margin)` does not overlap the `CROSSHAIR` bounds. |
| U2 | `crosshairNeverOverlapsVisibleTick_candle` | Same sweep with CandleChart geometry. |
| U3 | `hidesOnlyCollidingTicks` | Scrub exactly at tick 1 → tick 1 hidden, ticks 0, 2, 3 visible (both charts). |
| U4 | `topAndBottomClamp` | Scrub above max → top tick hidden, the other 3 visible. Below min → bottom tick hidden. |
| U5 | `idleReferenceHidesOnlyCollidingTick` | Idle, `reference` = a tick value → that tick hidden. `reference` halfway between ticks → all 4 visible (DayChart, `pane = 300f`). |
| U6 | `idleNowDoesNotOverlapTick` | Historical idle with `liveMark` near a tick: no visible tick overlaps the `NOW` box. |
| U7 | `randomSweepNoGutterOverlap` | 500 random `(reference?, liveMark?, scrubPrice?)` with `Random(42)`, both geometries: no visible tick overlaps any tag (with margin), and (existing rule) no two tags overlap. |
| U8 | Existing 4 tests | Still pass unchanged (`bounds` has a default value). |

**Instrumented, extend `tests/android/instrumented/ChartCrosshairAndSwipeTest.kt`** (same fixture: replay `2026-12-07T16:30`, NVDA, `priorDay` with close 132.82, 20 month bars). New test `crosshairNeverCoversAxisTick`:
- For width in `{345, 1100}` × locale in `{zh, en}`, on **today (1D)**, **the historical day** (one `‹` tap), and **1M** (`CandleChart`):
  1. Press and hold: `down(x0)`. For DayChart, `advanceTimeBy(600)` to pass the long-press (`pageable` path). For CandleChart, `down` is enough.
  2. **Sweep while held:** `moveTo` 40 evenly spaced x positions across the plot (`0.02 … 0.98 × (canvasWidth − gutter)`), and `waitForIdle()` after each move.
  3. At each step, read `GutterTagsKey` and `AxisTicksKey`. Assert: `tags.map { it.kind } == [CROSSHAIR]`. For every tick with `visible`: `!tick.bounds.inflate(2.dp px).overlaps(crosshair.bounds)`. At least 3 of the 4 ticks are visible.
  4. Record the step with the smallest `|crosshair.centerY − tick.baseline|` over the hidden ticks (the "near a tick" position). Move back to that x, take the shot (§1.6), then `up()`.
  5. After `up()`: no `CROSSHAIR`. Every visible tick is clear of `REFERENCE` / `NOW` (idle rule).
- Keep `crosshairHidesReferenceAndNowWhileScrubbing` as it is.
- `IdleRedrawTest`: unchanged, must still pass (0 idle frames after a scrub ends).

### 1.6 Shots

Output dirs: `~/market_viewer_notes/v0.1.9-crosshair2/` (all files) and `docs/screenshots/v0.1.9-crosshair2/` (the same files). Theme Dark. Taken **with the finger still down**, like 8g.

Name pattern: `chart-r8h-{before|after}-crosshair-{today|history|1m}-{cover|inner}-{zh|en}[-zoom].png`. Full matrix: 2 builds × 3 pages × 2 widths × 2 locales = **24 full shots + 24 zoom crops**.

| Page | How |
|---|---|
| `today` | 1D page 0 |
| `history` | 1D, one `‹` tap (reference = 132.82) |
| `1m` | tap `1M` / `1月` (CandleChart) |

**Crosshair position.** It must be the same x in before and after, and it must put the chip next to a tick:
1. Run the **after** build first. The test in §1.5 picks the "near a tick" x per (page, width, locale) and writes `xFraction` (x / canvas width) to `files/round8h/positions.tsv`.
2. Build **before** from `53aba5d` in a separate worktree. Add only a capture test (`ChartCrosshairCapture.kt`, no `AxisTicksKey`, since it does not exist there) that reads the same `positions.tsv` (pass it with `-e positions <path>` or push it to the same app dir), holds the crosshair at that `xFraction`, and takes the shot. **Do not modify app code in the before build.**
3. Expected: in every before shot, the chip touches or covers a gray tick. In every after shot, that tick is gone and its grid line remains.

**Zoom crops (`-zoom`).** Crop around the gutter at native device pixels, then scale **3× with nearest-neighbour** (no smoothing, so pixel overlap is visible):
- x: from `gutterLeft − 16.dp` to the canvas right edge.
- y: from `chip centerY − 40.dp` to `chip centerY + 40.dp`, clamped to the canvas.
- Convert from canvas to screen with the canvas `boundsInRoot` (or `boundsInWindow` plus the status bar, whichever matches the screenshot; verify on one frame).
- Add a helper next to `captureReleaseFrame`: `captureZoom(inst, out, name, bounds: Rect, factor = 3)`. It uses `Bitmap.createScaledBitmap(crop, w*3, h*3, /* filter = */ false)` and writes without the `maxWidth` cap.

Report in the PR: for every after shot, the chip text, the hidden tick text, and the visible tick texts (from semantics).

---

## 2. Merged-Lots Evidence Image (No App Change)

### 2.1 Goal

One image per (width, locale) that shows the 3 NVDA lots in 编辑持仓 / Positions, the single merged NVDA row in 盈亏 · 持仓明细 / P&L Holdings, and the calculation that links them.

Output: `lots-r8h-merged-evidence-{cover|inner}-{zh|en}.png`, 4 files, **each < 300 KB**, in `~/market_viewer_notes/v0.1.9-crosshair2/` and `docs/screenshots/v0.1.9-crosshair2/`.

A reference implementation and reference outputs (made from the 8g shots) are in `docs/design/mockups/round8h/`:
- `compose_merged_evidence.py`. Run with `python3 -I docs/design/mockups/round8h/compose_merged_evidence.py <shots dir> <out dir> [--prefix lots-r8g]`.
- `lots-r8h-merged-evidence-{cover,inner}-{zh,en}.png` (about 50–65 KB each).

### 2.2 Sources

Use the 8g captures in `~/market_viewer_notes/v0.1.9-pnl-opendate/shots/`:
- `lots-r8g-edit-multilot-{cover,inner}-{zh,en}.png` (编辑持仓 / Positions table with 5 lots)
- `lots-r8g-pnl-merged-{cover,inner}-{zh,en}.png` (P&L holdings table)

Cover files are 720 × 1752 px. Inner files are 1280 × 977 px. If those files are missing or show different data, recapture the same fixture with `LotTableDeviceTest` / `PnlTableDeviceTest` (Dark, the 8g `-e releaseShots yes` path) and re-measure the crop boxes.

### 2.3 Layout

| Width | Layout | Why |
|---|---|---|
| **cover** | **Stacked**, 720 px wide: edit-table panel → arrow ↓ → calculation card → arrow ↓ → P&L panel | Two 720-px crops side by side would make a 1440-px image of narrow, tall columns. Stacking keeps the native 1:1 pixel size and the reading order "lots → math → merged row". |
| **inner** | **Side by side**: edit panel (left) → arrow → → P&L panel (right). Calculation card below, full width. About 1748 × 745 px. | Each inner crop is wide and short, so side by side fits well and puts the 3 lots and the merged row on the same visual band. |

Crop boxes `(left, top, right, bottom)` in source pixels (no scaling, 1:1):

| Panel | cover | inner |
|---|---|---|
| Edit table crop | `(0, 196, 720, 845)` (summary line, header, 5 rows) | `(430, 110, 1270, 535)` |
| **Highlight: 3 NVDA lots** | `(18, 333, 702, 633)` | `(439, 187, 1259, 354)` |
| P&L crop | `(0, 655, 720, 1130)` (持仓明细 header, column header, 3 rows) | `(420, 270, 1280, 580)` |
| **Highlight: merged NVDA row** | `(18, 823, 716, 921)` | `(424, 368, 1278, 423)` |

Draw the highlight boxes on the source image **before** cropping.

### 2.4 Style

- Background `#000000` (same as the Dark screenshots).
- Highlight boxes, arrows, and panel titles: amber **`#FFB340`** (the app's dark-theme stale/amber tint). It is distinct from the market green and red and from the blue accent, so it is not read as data. Highlight: rounded rect, radius 10 px, stroke 4 px.
- Panel title above each crop, 26 px, amber. zh font: **Noto Sans CJK SC** (or Microsoft YaHei `msyh.ttc` if Noto is not installed). en font: **Roboto Medium**.
- Calculation card: fill `#1C1C1E`, 2 px amber border, radius 14 px, 24 px text. Labels in `#9898A0` in a fixed left column. Values in `#EBEBF0`. The average-cost line is all amber (it is the number being proved).
- Roboto has no `→` glyph: the en text avoids it (see below). zh uses `→`.
- Save as an optimized PNG with a 256-color palette (no dithering). This gives about 50–65 KB, well under 300 KB.

### 2.5 Text

| | zh | en |
|---|---|---|
| Edit panel title | `编辑持仓 · NVDA 共 3 笔买入` | `Positions · 3 NVDA lots` |
| P&L panel title | `盈亏 · 持仓明细 · 合并为 1 行` | `P&L Holdings · merged into 1 NVDA row` |
| Line 1 | `数量` `100 + 40 + 20 = 160 股` | `Shares` `100 + 40 + 20 = 160` |
| Line 2 | `成本` `115.00×100 + 118.00×40 + 180.00×20` | `Cost` `115.00×100 + 118.00×40 + 180.00×20` |
| Line 3 | `= 11,500 + 4,720 + 3,600 = 19,820` | same |
| Line 4 (amber) | `均价` `19,820 ÷ 160 = 123.875 → $123.88（四舍五入到分）` | `Avg cost` `19,820 ÷ 160 = 123.875, rounds to $123.88` |
| Line 5 | `开仓日期` `取最早一笔：2024/06/03` | `Opened` `earliest lot, Jun 3, 2024 (2024/06/03)` |

### 2.6 Verification (Required)

The implementer must check each number against the app, not against this doc:
- From the 8g shots: the edit table shows NVDA `115.00 × 100 (24/06/03 · Jun 3, 2024)`, `118.00 × 40 (25/03/14)`, `180.00 × 20 (26/02/10)`. The P&L row shows `160`, `$123.88`, `2024/06/03` (zh) / `Jun 3, 2024` (en inner). These match the brief.
- Fixture: `tests/android/unit/LotsTest.kt:32–34` (`n1` 100 @ 115.0, 2024-06-03; `n2` 40 @ 118.0, 2025-03-14; …). The device test uses a split-adjusted `nvda-1` (`LotTableDeviceTest.kt:44`, 10 @ 1150 adjusted by a 10:1 split → 100 @ 115). Confirm the adjusted values that are shown.
- Rounding: `formatPrice` uses `String.format(Locale.US, "%.2f")` (`Models.kt:70`), which is HALF_UP. 123.875 is exact in binary (123 + 7/8), so it shows `123.88`.
- **If any value in a new capture differs, use the real values in the annotation and report the difference in the summary.** Do not edit the app to match the doc.
- Check that each output is < 300 KB (`stat -c %s`), and look at all 4 at 100%: the highlight boxes enclose exactly the 3 NVDA lots and the one NVDA row, and no text is clipped.

---

## 3. Date Format: Out of Scope

The edit table compact tier uses zh `yy/MM/dd` (en `M/d/yy`). The P&L table uses `yyyy/MM/dd` (en `MMM d, yyyy`). This difference is **by design** ([round8g-lots-edit-table.md §6.2](round8g-lots-edit-table.md): the compact 持仓日期 column is 72 dp). **Do not change either format in round 8h.** The evidence image shows both as they are. The annotation uses the P&L format.

---

## 4. Implementer Checklist

1. `DayChart.kt`: `GutterTag.bounds`, `LabelMetrics`, `AxisTick`, `AxisTicksKey`, `labelBox`, `withBounds`, `axisTicks`. Move tick labels out of the backdrop. Draw ticks from `ticks`, then tags. Remove the `19.sp` rule.
2. `CandleChart.kt`: `BoxWithConstraints` for `right`, `tags` with bounds, `ticks`. Draw ticks, the base tag, and the chip from `tags` / `ticks`. Remove the `16.dp` rule and the separate chip code.
3. Unit tests U1–U8. Instrumented `crosshairNeverCoversAxisTick`. `IdleRedrawTest` passes.
4. Shots §1.6 (24 + 24) and evidence images §2 (4), copied to both output dirs.
5. Version stays 0.1.9 / 10. Date formats unchanged.
