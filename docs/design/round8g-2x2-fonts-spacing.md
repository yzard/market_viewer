# Round 8g (C): 2×2 Widget — Bigger Fonts From the Horizontal Gap, Tighter Vertical Spacing, 4–5 Rows

Delta spec on top of [round8c-widget-footer-icons.md](round8c-widget-footer-icons.md) and [round8d-2x2-row-cap.md](round8d-2x2-row-cap.md) for `SmallWidget` (2×2) of app `info.zhuoyin.marketviewer` **v0.1.9 (versionCode 10, unchanged)**, base `f497711`. Request: Zhuo via 幕僚长, Dec 10 2026, 4:09 AM ET (addendum 3). Fold 8 test feedback from addendum 4 (4:17 AM) is folded in: the real 2×2 cells logged **inner 257×217 dp** and **cover 272×234 dp**, both with `rows=5`.

Other round 8g docs: [round8g-pnl-open-date.md](round8g-pnl-open-date.md), [round8g-lots-edit-table.md](round8g-lots-edit-table.md), [round8g-edit-table-entry-reorder-delete.md](round8g-edit-table-entry-reorder-delete.md), [round8g-chart-sort-fixes.md](round8g-chart-sort-fixes.md). §0 of that last doc explains why the 2×2 list scrolls. No widget code reads positions, so the lots change does not touch widgets.

Scope: `WidgetFit.kt` (font and geometry ladder for `WidgetSize.Small`) and tests. **`StockWidget.kt` `Cell` row math, `widget_row.xml`, `widget.xml`, 2×4, and 4×4 do not change.**

---

## 0. Findings and Decision Summary

### 0.1 Where the Gap Comes From (Code Audit of `f497711`)

`widget_row.xml` gives `@id/symbol` `layout_width="0dp" layout_weight="1"`. `@id/session_col` is `wrap_content`, right-aligned, and directly left of `@id/chart`. **Every pixel that `WidgetFit` does not hand to a font or the sparkline ends up as empty space between the symbol and the session price.** `Cell.fit()` (`WidgetFit.kt:76-121`) picks the **first** ladder style where the widest symbol fits, then gives the leftover to the sparkline, but only up to `chartWidth + 12 × tallness` (28–40 dp). The ladder's largest 2×2 style is `smallBase` × at most **1.16** (`tallStyles`, `+16 % × tallness`). In wide cells nothing larger exists, so the leftover stays as a gap.

Simulated with Roboto metrics, the 11-ticker preview fixture, an overnight session, density 2.625, and One UI `R = 28dp`:

| Window (dp) | Rows × row height | `f497711` style (sym / session / price / chg sp) | Visible gap symbol → session |
|---|---|---|---:|
| **Fold 8 inner, logged 257×217** | 5 × 39.5 | 12.5 / 9.5 **+chg** / 11.5 / 9.0 | **46.3 dp** |
| **Fold 8 cover, logged 272×234** | 5 × 43.0 | 13.0 / 10.0 **+chg** / 12.0 / 9.5 | **50.5 dp** |
| inner landscape 196×156 | 4 × 34.5 | 12.5 / 9.5 / 11.5 / 9.0 | 21.5 dp |
| tall 220×360 | 5 × 68.0 | 14.5 / 11.0 / 13.5 / 10.5 | 16.2 dp |
| cover 4×5 152×180 | 5 × 32.0 | 10.0 / 8.0 / 10.0 / 8.0 | 6.6 dp |
| reference 168×162, 168×200, 168×260, 132×* | — | — | 1.0–3.4 dp (no visible gap) |

The real Fold 8 2×2 cells are **much wider (257–272 dp) than any window we simulated in 8c/8d (≤ 220 dp)**. That is where Zhuo sees the gap.

### 0.2 Decisions

| # | Requirement | Decision |
|---|---|---|
| 1 | Use the gap for bigger fonts | Replace the Small `tallStyles` front of the ladder with a **continuous grow ladder**: scale `s` from **1.36 down to 1.00 in 0.02 steps** applied uniformly to symbol, session, icon, price, change, and capsule. Pick the **largest `s`** that fits horizontally (the widest symbol needs no compression beyond the existing 3-em rule) **and** vertically (content ≤ row height − 2 × 2 dp). The remaining slack goes to the sparkline (up to 40 × 21 dp), as today. |
| 2 | Session change % | Kept when it fits. A with-change candidate wins if its scale is within **0.16** of the best no-change scale (§1.3). This keeps `+chg` on the real Fold cells (as `f497711` shows) and drops it only where it would cost more than about 2 sp of symbol size. |
| 3 | Gap rule | The visible gap = `symbolGap` (**4 dp**, the chosen minimum, unchanged) + residual slack. The residual is **< 2 dp** whenever the sparkline is below its 40 dp cap. Acceptance: **gap ≤ 6.0 dp in every test window** (`f497711`: up to 50.5 dp). |
| 4 | Tighter vertical spacing | Row pitch and row count are **unchanged** (rows still fill the cell evenly, 8d). The tightening is **inside** each row: fonts and the capsule grow until the row's content leaves only **≥ 2 dp** top/bottom padding (`VMIN`). The divider stays `0.5 dp` and the outer padding stays corner-safe (8c/8d). At the Fold sizes the inner padding goes from 5.3/6.5 dp to **2.0/2.2 dp**. |
| 5 | Row counts | **Unchanged everywhere** (`Cell.visibleRows`/`rowHeight` untouched): 5 rows on all tall and reference cells, 4 on `132×140` and `196×156`. The ladder only sizes content inside fixed rows, so it cannot change the count. |
| 6 | Must stay | No footer on 2×2/2×4. Session icon left of the extended price. Session column right-aligned just before the sparkline. Sparkline at every size (min 16 dp wide). Full-precision prices with cents. Rows whole and corner-safe. All of these are untouched by construction (layout XML and row math unchanged). |

---

## 1. Algorithm (`WidgetFit.kt`)

### 1.1 Constants

```kotlin
private const val GROW_MAX = 1.36f      // caps the 2x2 at symbol 17.0sp / price 15.5sp, so a 2x2 row never outweighs the detail page's list rows
private const val GROW_STEP = .02f      // ≈0.25sp per step on the symbol; with half-sp rounding every 0.5sp size is reachable
private const val VMIN = 2f             // dp of air kept above and below the tallest row element
private const val PREFER_CHANGE = .16f  // keep session change % if it costs ≤ 0.16 of scale (≈2sp of symbol)
private const val SPARK_MAX_W = 40      // dp, same ceiling as 8d's 28 + 12
private const val SPARK_MAX_H = 21      // dp, same as 8d
private const val LINE = 1.172f         // Roboto (ascent + descent) / em, includeFontPadding = false
```

### 1.2 Candidates

```kotlin
private fun grown(scale: Float, tallness: Float, change: Boolean) = smallBase.copy(
    symbol = half(12.5f * scale), session = half(9.5f * scale), icon = half(8.5f * scale),
    price = half(11.5f * scale), change = half(9f * scale),
    cap = (43 * scale).roundToInt(), priceColumn = (43 * scale).roundToInt(),
    capHeight = half(13.5f * scale) + half(3.5f * tallness),                 // 8d tall-row capsule boost kept
    pricePad = when { tallness >= .5f -> 1.5f; tallness >= .15f -> 1f; else -> 0f },
    showSessionChange = change)                                              // gaps stay smallBase: symbolGap 4, chartGap 5, priceGap 5, capPad 3

private fun RowStyle.contentHeight() = maxOf(LINE * symbol, LINE * price + pricePad + capHeight, sparkHeight.toFloat())
private fun RowStyle.fitsRow(rowHeight: Float) = contentHeight() <= rowHeight - 2 * VMIN
```

`tallness` keeps its 8d definition, `((rowHeight − 35) / 21).coerceIn(0, 1)`. It now only drives the capsule boost, `pricePad`, and the sparkline height. It **no longer limits font scale**. Font scale is limited by measured space.

### 1.3 Selection

```kotlin
internal fun Cell.fit(entries: List<WidgetEntry>, density: Float): WidgetFit {
    // … paint, px(), widest(), measure() unchanged …
    if (size == WidgetSize.Small) {
        val rh = rowHeight(true)
        val t = ((rh - 35f) / 21f).coerceIn(0f, 1f)
        val scales = generateSequence(GROW_MAX) { it - GROW_STEP }.takeWhile { it >= 1f - 1e-4f }.toList()
        fun firstFit(styles: List<RowStyle>): WidgetFit? = styles.firstNotNullOfOrNull { style ->
            val fit = measure(style, false)
            val need = minOf(widest(Typeface.DEFAULT_BOLD, style.symbol) { it.ticker.symbol }, ceil(3 * style.symbol * density).toInt())
            if (need > fit.symbolPx) null else grownSpark(style, fit, need, rh)   // §1.4
        }
        val withChange = firstFit(scales.map { grown(it, t, true) }.filter { it.fitsRow(rh) })
        val without = firstFit(scales.map { grown(it, t, false) }.filter { it.fitsRow(rh) })
        if (withChange != null && (without == null ||
                withChange.style.symbol >= without.style.symbol - half(12.5f * PREFER_CHANGE))) return withChange
        if (without != null) return without
        // Nothing at scale >= 1 fits: fall through to the unchanged f497711 shrink tail (smallStyles.drop(2) with the
        // 8d tall capsule/pricePad adjustments) and, for width < 240, the existing stacked fallback.
    }
    // … existing ladder loop for the remaining styles, unchanged …
}
```

- **Order and determinism:** each pass scans `s` from high to low and returns the first fit. Equal inputs give equal output.
- **Prefer-change rule:** `half(12.5 × 0.16) = 2.0sp`. A with-change style is used if its symbol is at most 2 sp smaller than the best without-change style. Effect: on 257/272 dp cells change % is kept (as at `f497711`), while in the narrow tall `220×360` the no-change style wins by 4 sp.
- **Vertical filter first:** styles that cannot fit the row are never measured, so a wide but short cell (`168×162`, 28.5 dp rows) never grows past `s = 1`. At 28.5 dp, `contentHeight(s=1) = 13.48 + 13.5 = 26.98 > 24.5`, so it falls through to the `f497711` tail exactly as before.

### 1.4 Sparkline Absorbs the Residual

```kotlin
private fun grownSpark(style: RowStyle, fit: WidgetFit, need: Int, rh: Float): WidgetFit {
    val extra = ((fit.symbolPx - need) / density).toInt()
    val w = minOf(SPARK_MAX_W, style.sparkWidth + extra)                                        // base 28
    val h = minOf(SPARK_MAX_H, maxOf(style.sparkHeight, (w * 15f / 28f).roundToInt()), (rh - 2 * VMIN).toInt())
    return if (w == style.sparkWidth && h == style.sparkHeight) fit else measure(style.copy(sparkWidth = w, sparkHeight = h), false)
}
```

This is the `f497711` rule with the width cap fixed at 40 dp, independent of `tallness`. Leftover pixels go to the chart before they become a gap.

---

## 2. Expected Results per Window

Simulation: Roboto Bold/Medium (`hmtx` advance widths), SemiBold approximated as the Medium/Bold mean, density 2.625, `R = 28dp` (`horizontal` 12/13 dp, `top = bottom = 8dp`), overnight session at 0.9986 × price, IBKR without session print, SPCX without quote. The implementer must reproduce these with the real `TextPaint`. **Expect ±0.5 sp** differences from SemiBold rendering and `roundToInt` vs. banker's rounding. Unit tests (§4.1) assert the **properties** (gap, fit, monotonicity, counts), not these literal sizes, except where marked.

### 2.1 Preview Fixture (3-digit prices: 669.37, 518.42 …)

| Window | Rows × h | **Before** sym / ses / price / chg · cap h · spark · gap | **After** sym / ses / price / chg · cap h · spark · gap | Row padding before → after |
|---|---|---|---|---|
| reference 168×162 | 5 × 28.5 | 11.5 / 9.0 / 11.0 / 8.5 · 13.5 · 28×15 · 3.4 | **unchanged** (vertically full) | 1.1 → 1.1 |
| cover 132×140 | 4 × 30.5 | 8.5 / 7.5 / 8.5 / 7.0 · 13.0 · 24×13 · 1.0 | **unchanged** (horizontally full) | 3.8 → 3.8 |
| cover 4×5 152×180 | 5 × 32.0 | 10.0 / 8.0 / 10.0 / 8.0 · 13.0 · 28×14 · 6.6 | 10.0 / 8.0 / 10.0 / 8.0 · 13.0 · **32×17** · **2.8** | 3.6 → 3.6 |
| inner portrait 168×200 | 5 × 36.0 | 11.5 / 9.0 / 11.0 / 8.5 · 13.5 · 28×15 · 3.4 | **unchanged** | 4.8 → 4.8 |
| inner landscape 196×156 | 4 × 34.5 | 12.5 / 9.5 / 11.5 / 9.0 · 13.5 · 28×15 · **21.5** | **14.0 / 10.5 / 13.0 / 10.0** · 15.0 · 32×17 · **5.1** | 3.8 → **2.1** |
| tall 132×200 | 5 × 36.0 | 8.5 / 7.5 / 8.5 / 7.0 · 13.0 · 24×13 · 1.0 | **unchanged** | 6.5 → 6.5 |
| tall 132×240 | 5 × 44.0 | 8.5 / 7.5 / 8.5 / 7.0 · 14.5 · 24×13 · 1.0 | **unchanged** | 9.3 → 9.3 |
| tall 152×240 | 5 × 44.0 | 10.0 / 8.0 / 10.0 / 8.0 · 14.5 · 32×17 · 2.8 | **unchanged** | 8.4 → 8.4 |
| tall 168×260 | 5 × 48.0 | 11.5 / 9.0 / 11.0 / 8.5 · 15.5 · 28×15 · 3.4 | **unchanged** | 9.1 → 9.1 |
| tall 196×300 | 5 × 56.0 | 14.5 / 11.0 / 13.5 / 10.5 · 17.0 · 28×15 · 4.0 | 14.5 / 11.0 / 13.5 / 10.5 · **19.0** · 28×15 · 4.0 | 10.8 → 9.8 |
| tall 220×360 | 5 × 68.0 | 14.5 / 11.0 / 13.5 / 10.5 · 17.0 · 40×21 · **16.2** | **17.0 / 13.0 / 15.5 / 12.0** · 22.0 · 30×16 · **4.8** | 16.8 → 13.2 |
| **Fold inner 257×217** | 5 × 39.5 | 12.5 / 9.5+chg / 11.5 / 9.0 · 14.5 · 31×16 · **46.3** | **15.5 / 12.0+chg / 14.5 / 11.0** · 17.5 · 37×20 · **4.8** | 5.3 → **2.0** |
| **Fold cover 272×234** | 5 × 43.0 | 13.0 / 10.0+chg / 12.0 / 9.5 · 15.0 · 33×17 · **50.5** | **17.0 / 12.5+chg / 15.5 / 12.0** · 19.5 · 39×21 · **5.1** | 6.5 → **2.2** |

### 2.2 Stress Fixture (4-digit prices with cents, `1234.56`, session `1232.83 -1.63%`)

| Window | Before (sym / ses / price · gap) | After (sym / ses / price · gap) |
|---|---|---|
| reference 168×162 | 11.0 / 8.5 / 10.5 · 3.5 | unchanged |
| cover 132×140 | 8.5 / 7.5 / 8.5 · 0.6 (spark 16) | unchanged |
| inner landscape 196×156 | 12.5 / 9.5 / 11.5 · 15.4 | **14.0 / 10.5 / 12.5 · 4.0** |
| tall 196×300 | 13.5 / 10.5 / 12.5 · 4.8 | **14.0 / 10.5 / 12.5 · 4.0** |
| tall 220×360 | 14.5 / 11.0 / 13.5 · 9.0 | **16.0 / 12.5 / 15.0 · 4.8** |
| Fold inner 257×217 | 12.5 / 9.5+chg / 11.5 · 40.6 | **15.5 / 12.0+chg / 14.5 · 4.8** |
| Fold cover 272×234 | 13.0 / 10.0+chg / 12.0 · 44.8 | **17.0 / 12.5+chg / 15.5 · 4.4** |

No window regresses to a smaller font than `f497711` in either fixture. Prices always render full precision with cents (`formatPrice`, no ellipsis).

### 2.3 Row Counts (Unchanged, Asserted)

| Window | 132×140 | 196×156 | 168×162 | 152×180 | 168×200 | 132×200 | 132×240 | 152×240 | 168×260 | 196×300 | 220×360 | 257×217 | 272×234 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `visibleRows` | **4** | **4** | 5 | 5 | 5 | 5 | 5 | 5 | 5 | 5 | 5 | 5 | 5 |

Tightening is done inside rows, so the 28.5 dp pitch threshold that decides 4 vs 5 is not touched. Small covers stay at 4. Nothing can exceed the 5-row cap. Reference cells do not drop below 5.

### 2.4 Vertical Numbers (Exact)

| Element | `f497711` | **8g** |
|---|---|---|
| Row height | `Cell.rowHeight()` fill (8d) | unchanged |
| Row divider | `0.5dp` (`R.id.rule`), even-divider rule for `rowHeight > 35` | unchanged |
| Outer top/bottom padding | `(.29 × R).roundToInt().coerceIn(7, 10)` + even remainder | unchanged (corner-safe) |
| Minimum inner padding (content to row edge) | implicit (0–17 dp) | **≥ 2 dp**, enforced by `fitsRow()` |
| Capsule height | `13.5 + half(3.5 t)` (tall) | `half(13.5 s) + half(3.5 t)` |
| Price → capsule gap (`pricePad`) | 0 / 1 / 1.5 dp by tallness | unchanged |

---

## 3. Implementation Checklist

1. `WidgetFit.kt`: add the constants (§1.1), `grown()`, `contentHeight()`, `fitsRow()`, `grownSpark()`, and the Small branch in `fit()` (§1.3). Delete `tallStyles()`, which is now unused. Keep `smallStyles` and `smallBase`.
2. Keep the stacked fallback and the `ScaleXSpan` symbol compression (`StockWidget.kt:367-371`) exactly as they are.
3. No change to `StockWidget.kt`, layouts, Medium, or Large.
4. Add debug-only `MVWidgetSize` log fields: `scale=<s> change=<bool> gap=<dp>` (extend the 8d log line), so a Fold capture shows the chosen step.

---

## 4. Tests

### 4.1 Unit — `tests/android/unit/WidgetFitTest.kt` (Robolectric, as other `TextPaint` tests; density 2.625 and 3.0)

Windows `W = {168×162, 132×140, 152×180, 168×200, 196×156, 132×200, 132×240, 152×240, 168×260, 196×300, 220×360, 257×217, 272×234}`. Radius 28 (and 24 for the count test). Fixtures: `previewMarketState()` overnight (3-digit) and the 4-digit stress set (§2.2). Each runs with session prints present and with IBKR-style missing prints.

1. `rowCountsUnchanged`: `visibleRows` per §2.3, for `R ∈ {24, 28}`.
2. `noOverflowOrClipAtAnyWindow`: for each window and fixture, `fit.symbolPx ≥ min(widestSymbol, 3 em)`. Widest price text ≤ `pricePx`. Widest change + 2 × capPad ≤ `capPx`. `horizontal×2 + symbolPx + sessionPx + symbolGap + spark + chartGap + priceGap + pricePx ≤ width` (px). `style.contentHeight() ≤ rowHeight − 4dp`.
3. `gapIsAtMostSixDp`: `gapDp = (fit.symbolPx − widestSymbolPx) / density + style.symbolGap ≤ 6.0` for every window and fixture (`f497711` fails at 257, 272, 196×156, 220×360, 152×180).
4. `foldCellsGrowFonts` (marked exact, ±0.5 sp): 257×217 → `symbol ∈ [15.0, 16.0]`, `showSessionChange == true`. 272×234 → `symbol ∈ [16.5, 17.0]`, `showSessionChange == true`.
5. `neverSmallerThanF497711`: for every window, `after.symbol ≥ before.symbol` and `after.price ≥ before.price`. Keep a frozen copy of the `f497711` ladder in the test as `legacyFit()` for comparison.
6. `monotonicInWidth`: for `h = 240` and `w` from 132 to 300 in steps of 4, the chosen `symbol` is non-decreasing.
7. `verticallyFullCellsDoNotGrow`: 168×162 (28.5 dp rows) → `symbol == 11.5` (3-digit fixture), equal to `f497711`.
8. `sparklineKeptAtEverySize`: `sparkWidth ≥ 16`, `sparkHeight ≥ 13` everywhere. Width ≤ 40, height ≤ 21.
9. `sessionColumnBeforeSparkline`: layout order invariant on the inflated row (Robolectric `RemoteViews.apply`): `session_col.right ≤ chart.left` and `session_icon.right ≤ session_quote.left`.
10. Update `WidgetSizingTest.wholeRowsFillSmallCellsAtEveryResizeHeight`: no change expected. It must still pass.

### 4.2 Instrumented — `WidgetPreviewTest.kt` / `HostedWidgetTest.kt`

1. `smallWidgetGapReducedAtFoldSizes`: render `Cell(257,217,Small)` and `Cell(272,234,Small)` via `WidgetComparison.capture` style. For row 0: `gap = session_icon.left − (symbol.left + symbol.paint.measureText(symbol.text))` → **≤ 6 dp** (`dpi`-scaled). `symbol.textSize / density ≥ 15`.
2. `smallWidgetHasNoFooter`: `R.id.caption_bar` and the footer layout are `GONE`, and the `ListView` has no footer child, at all 13 windows.
3. `sessionIconLeftOfExtendedPrice`: for every row with a print, `session_icon` is `VISIBLE`, `right ≤ session_quote.left`, and the drawable tint equals the session tint.
4. `sparklinePresentEveryRow`: `R.id.chart` `VISIBLE` with a non-null bitmap of the expected `sparkWidth × sparkHeight` (±1 px).
5. `rowsWholeAndCornerSafe`: the last visible row's bottom ≤ list bottom (no half row). The first row's top ≥ `top` padding.
6. Keep `WidgetPreviewTest.kt:90` (`220×360` symbol ≥ 14 sp). It now gets 17 sp.
7. `IdleRedrawTest`: widget hosting must still record **0 idle frames** (no change expected; RemoteViews are static).

### 4.3 Shot List (`WidgetComparison`, suite `widget-r8g`; Dark `en`, Light `zh`, as earlier sets)

For each window: **before** = build `f497711` (`git stash`/worktree checkout of `f497711`, same suite) and **after** = 8g build. Overnight session for all. Regular session for the Fold sizes.

| # | Files | Window | Notes |
|---:|---|---|---|
| 1–4 | `{before,after}-2x2-reference-overnight-{en-dark,zh-light}.png` | 168×162 | Expected identical |
| 5–8 | `{before,after}-2x2-cover-overnight-{en-dark,zh-light}.png` | 132×140 | Expected identical (4 rows) |
| 9–12 | `{before,after}-2x2-cover-4x5-overnight-…` | 152×180 | Sparkline wider, gap 6.6 → 2.8 |
| 13–16 | `{before,after}-2x2-inner-portrait-overnight-…` | 168×200 | Expected identical |
| 17–20 | `{before,after}-2x2-inner-landscape-overnight-…` | 196×156 | Fonts +1.5 sp, gap 21.5 → 5.1 |
| 21–44 | `{before,after}-2x2-{132x200,132x240,152x240,168x260,196x300,220x360}-overnight-{en-dark,zh-light}.png` | tall Fold set | 220×360: 14.5 → 17 sp |
| 45–52 | `{before,after}-2x2-fold-inner-257x217-{overnight,regular}-{en-dark,zh-light}.png` | **257×217** | The reported gap; 46 → 5 dp |
| 53–60 | `{before,after}-2x2-fold-cover-272x234-{overnight,regular}-{en-dark,zh-light}.png` | **272×234** | 50 → 5 dp |
| 61–62 | `after-2x2-fold-{inner,cover}-stress4digit-en-dark.png` | 257×217, 272×234 | 4-digit prices with cents, `+chg` |

Plus a **device capture on the Fold 8** of the real home-screen widget on both screens (before and after) with `MVWidgetSize` logcat attached (`scale=`, `gap=`).

---

## 5. Conformance Checklist

1. On the Fold 8 (257×217 inner, 272×234 cover), the symbol, session price, price, and capsule are visibly larger and the gap between symbol and session price is about 4–6 dp.
2. Row counts are unchanged: 5 on tall and reference cells, 4 on 132×140 and 196×156.
3. No footer. Session icon left of the extended price. Session column right-aligned before the sparkline. A sparkline in every row. Full prices with cents. Whole, corner-safe rows.
4. No window renders smaller text than `f497711`.
