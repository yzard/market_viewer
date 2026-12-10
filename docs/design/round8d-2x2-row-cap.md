# Round 8d (v0.1.9) — `2×2` 5-Row Cap, Tall-Cell Row/Font Scaling, Launcher Size Resolution & `MVWidgetSize` Diagnostics

Follow-up to [round8c-widget-footer-icons.md](round8c-widget-footer-icons.md) and [widgets.md](widgets.md) §3.7, audited against tip **`56b6088`** (v0.1.9, `versionCode 10`). The release stays **0.1.9** (`versionCode 10`).

Source references are to `src/android/app/src/main/java/info/zhuoyin/marketviewer/{StockWidget.kt, WidgetFit.kt, Design.kt}`, `src/android/app/src/main/res/{layout/widget.xml, layout/widget_row.xml, xml/widget_small.xml}`, and `tests/android/{unit/WidgetSessionLineTest.kt, instrumented/WidgetPreviewTest.kt, instrumented/HostedWidgetTest.kt, instrumented/WidgetComparison.kt, instrumented/IdleRedrawTest.kt}` at `56b6088`.

---

## 0. Problem Statement, Root Cause & Decision Summary

### 0.1 Why the Real Galaxy Z Fold 8 Showed 7 Rows on `2×2` at `56b6088`

On Zhuo's physical Samsung Galaxy Z Fold 8, the `2×2` (`SmallWidget`) at tip `56b6088` rendered **7 ticker rows** instead of **5** on **both the inner screen and the cover screen** (rows `QQQ` through `AMD`), whereas our simulated cover (`132×140dp`) rendered 4 rows and our tallest simulated inner-portrait cell (`168×200dp`) only reached **6 rows**. This confirms that the real Fold 8 `2×2` cell is significantly taller than our simulations on **both** displays (a 21:9 cover screen on a `4×5` or `5×6` One UI grid yields tall `2×2` cover cells around `132×200–240dp` or `152×220–260dp`, well above `132×140dp`). Two independent mechanisms in `StockWidget.kt` at `56b6088` produce 7+ rows on a real Fold 8:

1. **Uncapped `Cell.visibleRows()` + `40.0dp` `rowHeight()` cap (`StockWidget.kt:43-48`)**:
   - At One UI `R = 28dp` (`top = bottom = 8dp`, no footer on `2×2`), `available = height - 16dp` and `visibleRows = floor((available + 0.5) / 28.5)`.
   - Any `2×2` cell — cover **or** inner — with `height >= 215dp` computes **7 rows** (`215–243dp` → `7`, `244–271dp` → `8`, `272–300dp` → `9`, `360dp` → `12`). Both a tall Fold 8 cover `2×2` (`~132–152 × 215–240dp`) and an inner-portrait `2×2` (`~168–196 × 220–300dp`) exceed `215dp` and immediately render 7+ dense rows.
   - Even if `visibleRows` alone were capped at `5`, keeping `rowHeight`'s existing `40.0dp` ceiling (`coerceIn(0f, 80f) / 2f`) would leave huge empty vertical bands at `height > 218dp` (`22dp` blank at `240dp`, `42dp` blank at `260dp`, `142dp` blank at `360dp`).
2. **Portrait `(MIN_WIDTH, MIN_HEIGHT)` fallback mismatch (`StockWidget.kt:154-163`)**:
   - `updateAll()` reads `OPTION_APPWIDGET_MIN_WIDTH` and `OPTION_APPWIDGET_MIN_HEIGHT` and **never reads `OPTION_APPWIDGET_MAX_WIDTH` or `OPTION_APPWIDGET_MAX_HEIGHT`**.
   - By Android's `AppWidgetManager` contract, portrait bounds are `(MIN_WIDTH, MAX_HEIGHT)` and landscape bounds are `(MAX_WIDTH, MIN_HEIGHT)`. Whenever `OPTION_APPWIDGET_SIZES` is absent, empty, or stale (a known One UI behavior across fold/unfold/widget-stack transitions), the fallback pairs **portrait width with landscape height** (e.g., `132×140dp` on cover or `168×156dp` on inner → `4 × 30.5–34.5dp`). Because `widget.xml` gives `R.id.ticker_list` `layout_height="0dp" layout_weight="1"`, the `ListView` expands to the real portrait height (`~230–260dp` → `214–244dp` list) and stacks `floor(244 / 35) ≈ 7` rows of `30.5–34.5dp`.

### 0.2 Decision Summary

| # | Requirement | Round 8d Decision |
|---|---|---|
| 1 | Cap `2×2` (`Small`) at **at most 5 ticker rows** at every size (cover, inner, ref, portrait & landscape); smaller cells `< 5` unchanged | Cap `Cell.visibleRows()` to `coerceAtMost(5)` for `WidgetSize.Small` only. Remove the `40.0dp` `rowHeight()` ceiling for `WidgetSize.Small` so the 5 rows always expand evenly to fill `available` height (`0–2.5dp` total remainder absorbed symmetrically into top/bottom padding; zero bottom empty band, zero half rows, full One UI `R = 28dp` corner clearance). Smaller cells (`132×140` cover → `4`, `196×156` inner landscape → `4`) stay **bit-for-bit identical** to Round 8c. |
| 1a | Use taller rows for slightly bigger fonts & proportional sparklines, clamped with zero clip/overflow | For `WidgetSize.Small` when `rowHeight > 35.0dp`, compute `tallness t = ((rowHeight - 35.0f) / 21.0f).coerceIn(0f, 1f)` (`t = 0` at `<= 35.0dp`, `t = 1` at `>= 56.0dp`). Scale tall-row candidate fonts up to `1.16×` (`14.5 / 11.0 / 13.5 / 10.5`, icon `10.0dp`, capsule up to `50×17.0dp`, `1.5dp` price-to-capsule gap, proportional sparkline up to `40×21dp`), measured through `WidgetFit`'s existing horizontal ladder so narrow tall cells (`168×260` Extended) never overflow or clip while wider tall cells (`196×300`, `220×360`) and Regular hours scale smoothly. |
| 1b | Robust launcher option / orientation / `TickerService` sizing under Samsung One UI quirks | Normalize all four `MIN/MAX` ints (handling swapped/zero/equal Samsung values; portrait = `(loW, hiH)`, landscape = `(hiW, loH)`). On API 31+, build `RemoteViews(Map<SizeF, RemoteViews>)` from exact `OPTION_APPWIDGET_SIZES` + normalized portrait/landscape + defensive above-max height anchors for `Small` (never injecting *smaller* synthetic keys that could hijack `getRemoteViewsToApply`). On API 26–30, use `RemoteViews(landscape, portrait)`. Add `densityDpi` to `TickerService`'s Intent URI for Fold cover↔inner parity (§3). |
| 2 | Preserve everything from Round 8c | **100% preserved:** footer-free `2×2`/`2×4` (`4×4` header & footer unchanged), always-on tinted vector session icons left of every extended price (`session_overnight`, `session_pre_market`, `◐` `session_after_hours`), right-aligned `session_col`, always-visible sparkline, full-precision prices with cents, whole rows. |
| 3 | Fold-tall test cases (cover + inner) + debug-only logcat tag (`MVWidgetSize`) | Add Fold-tall `2×2` test cells covering **both** tall cover cells (**`132×200`**, **`132×240`**, **`152×240`**) and tall inner cells (**`168×260`**, **`196×300`**, **`220×360`**) asserting `count == 5`, even row fill, zero bottom empty band, zero clipping/ellipsis. Add debug-only (`ApplicationInfo.FLAG_DEBUGGABLE`) `Log.d("MVWidgetSize", ...)` logging raw `MIN/MAX`, `OPTION_APPWIDGET_SIZES`, provider, orientation, dpi/radius, and resolved cells (§5). |
| 4 | Analyze `2×4` (`~344×260`) & `4×4` (`~344×520`) at tall Fold-like sizes | Report only (§6). **Default = do not change `2×4` or `4×4` row counts** (`4×4` fits 13–14 rows = whole watchlist with zero scroll; `2×4` is 2.4× wider than `2×2` with full L0 fonts and wide `54×18dp` sparklines so 7–8 rows remain clean). Both automatically inherit the safer `updateAll()` option normalization and `MVWidgetSize` logging. |

Mockups: §8 (`docs/design/mockups/round8d-2x2-tall-overnight-dark.html` & `@2x` PNG `< 300 KB`).

---

## 1. `2×2` Row-Count Cap, Row-Height Math & Corner Safety

### 1.1 Exact Formulas (`StockWidget.kt` — `Cell`)

All Round 8c horizontal/vertical insets (`Cell.horizontal`, `Cell.top`, `Cell.bottom`) and `Cell.available(extended)` remain **100% unchanged**:

```kotlin
// Unchanged from Round 8c:
// horizontal: 11..13dp (w < 155 on Small) / 12..15dp otherwise (13dp at R=28, 12dp at R=24)
// top = bottom = (.29f * radius).roundToInt().coerceIn(7, 10) (8dp at R=28, 7dp at R=24)
// available(extended) = height - top - bottom - headerHeight - if (header && extended) 16.5f else 0f

private val maxVisibleRows get() = if (size == WidgetSize.Small) 5 else Int.MAX_VALUE

fun visibleRows(extended: Boolean): Int {
    val pitch = if (header) 33.5f else 28.5f
    val raw = ((available(extended) + 0.5f) / pitch).toInt().coerceAtLeast(1)
    return raw.coerceAtMost(maxVisibleRows)
}

fun rowHeight(extended: Boolean): Float {
    val count = visibleRows(extended)
    val exact = (available(extended) - (count - 1) * 0.5f) / count
    val ceiling = if (size == WidgetSize.Small) Float.MAX_VALUE else 40.0f
    return (kotlin.math.floor(2f * exact) / 2f).coerceIn(0f, ceiling)
}
```

**Mathematical guarantees across all `2×2` heights (`110dp..480dp`, `R ∈ [16, 32]dp`):**
1. **Strict 5-row cap**: `visibleRows(extended) ∈ [1, 5]` for every `height`, both Extended and Regular (identical count in Extended and Regular because `2×2` has no footer).
2. **Smaller cells unchanged**: Whenever `available < 142.0dp` (i.e., `height < 158dp` at `R = 28dp`: Cover `5×6` `132×140` → `4` rows × `30.5dp`, Inner landscape `196×156` → `4` rows × `34.5dp`), `raw <= 4 < 5`, so `visibleRows` and `rowHeight` are **identical** to Round 8c.
3. **Zero empty band at bottom**: Because `rowHeight` snaps down by at most `< 0.5dp` per row (`floor(2 * exact) / 2`), total `extra = available - (count * rowHeight + (count - 1) * 0.5f)` is strictly bounded by:
   $$0 \le \text{extra} < 0.5 \times \text{count} \le 2.5\text{ dp}$$
   Split symmetrically across `top` (`+extra/2`) and `bottom` (`+extra - extra/2`) padding on `R.id.content` inside `frame()` (`StockWidget.kt:184-185`), every tall `2×2` cell allocates **99%+ of its available height evenly across the 5 rows** (`0..1.25dp` rounding pad per end).
4. **Pixel-exact `ListView` fit (`Cell.rowPixels`)**: `WidgetRows` distributes `bodyPixels` across `count` rows (`±1 px` Bresenham pitch) and puts `extraPadding` into `content` top/bottom padding, so `lastWholeBottom == list.height` at every DPI (`160`, `320`, `420`, `480`, `560`).
5. **Dividers & scroll pill**:
   - Divider after row `position` is `View.GONE` when `(position + 1) % rows.count == 0` (`StockWidget.kt:300`), so row 5 (the bottom visible row of page 1) never draws a trailing bottom hairline.
   - Scroll pill (`R.id.short_indicator`) shows whenever `state.tickers.size > cell.visibleRows(extended)` (i.e., `> 5` tickers on standard/tall `2×2`, `> 4` on `132×140` / `196×156`), pinned at `marginEnd = 4dp`, `marginTop = max(top + 16dp, radius)` along the straight right edge below the `R = 28dp` corner arc.

### 1.2 Corner-Safety Proof at One UI `R = 28dp` (Tall Cells Improve Clearance)

Container safe-box corners sit at `(hInset, vInset) = (13dp, 8dp)` (`R = 28dp`), giving `3.00dp` radial box clearance (`25.00dp < 28.00dp`). Inside the bottom row, `R.id.columns` vertically centers content (`gravity="center_vertical"`), so the bottom-right capsule edge sits at $y_{\text{cap}} = \text{bottomPad} + (\text{rowH} - \text{rightH}) / 2$:

| `2×2` Window (`R=28dp`) | `rowH` | `rightH` (Ext / Reg) | `y_cap` from bottom | Radial clearance to `R=28dp` arc |
|---|---|---|---|---|
| One UI ref `168×162` | `28.5dp` | `25.8 / 27.0dp` | `10.1 / 9.5dp` | **`4.6 / 4.2dp`** *(unchanged from 8c)* |
| Cover `5×6` `132×140` | `30.5dp` | `23.0 / 25.8dp` | `12.0 / 10.6dp` | **`5.4 / 4.4dp`** *(unchanged from 8c)* |
| **Cover tall `5×6` `132×200`** | `36.0dp` | `23.0 / 25.8dp` | `15.5 / 14.1dp` | **`7.6 / 6.8dp`** |
| **Cover tall `4×5` `152×240`** | `44.0dp` | `27.2 / 30.1dp` | `17.4 / 16.0dp` | **`8.8 / 8.0dp`** |
| Inner portrait `168×200` | `36.0dp` | `25.8 / 27.0dp` | `14.1 / 13.5dp` | **`7.5 / 7.1dp`** |
| Fold-tall `168×260` | `48.0dp` | `29.3 / 31.6dp` | `18.4 / 17.2dp` | **`10.2 / 9.5dp`** |
| Fold-tall `196×300` | `56.0dp` | `32.6 / 34.3dp` | `20.7 / 19.9dp` | **`11.3 / 10.9dp`** |
| Very tall `220×360` | `68.0dp` | `34.3 / 34.3dp` | `25.9 / 25.9dp` | **`12.8 / 12.8dp`** |

Taller rows push top/bottom ink further inward along the vertical axis; corner clearance increases monotonically from `4.2dp` to `12.8dp`.

---

## 2. Tall-Row Typography, Capsule & Proportional Sparkline Scaling (`WidgetFit.kt`)

### 2.1 Design Principle: Height-Driven Ceiling, Width-Validated Fit

On a tall `2×2` cell, vertical height can grow independently of horizontal width (compare narrow-tall `168×260` with `142dp` inner width vs wide-tall `220×360` with `194dp` inner width). Scaling fonts purely from `rowHeight` without checking horizontal width would overflow `168×260` Extended (where Round 8c L3 has only `1dp` horizontal slack).

Round 8d separates tall-row scaling into **two clean, monotonic mechanisms** inside `Cell.fit(entries, density, rowHeight)`:

1. **Normalized Tallness Factor `t` (`Small` only)**:
   ```kotlin
   val tallness = if (size == WidgetSize.Small) ((rowHeight - 35.0f) / 21.0f).coerceIn(0f, 1f) else 0f
   ```
   - `rowHeight <= 35.0dp` (`132×140` `30.5`, `168×162` `28.5/29.0`, `152×180` `32.0`, `196×156` `34.5`): **`tallness = 0.0` → 100% bit-for-bit identical to Round 8c.**
   - `rowHeight = 36.0dp` (`168×200`): `tallness = 0.05` (keeps crisp 8c fonts with generous `36.0dp` row spacing).
   - `rowHeight = 48.0dp` (`168×260`): `tallness = 0.62`.
   - `rowHeight >= 56.0dp` (`196×300` `56.0`, `220×360` `68.0`, up to `480dp`): **`tallness = 1.00` (clamped)** so typography stays refined and proportional (never oversized even at `220×480`).

2. **Clamped Vertical Polish + Height-Boosted Top Ladder Candidates**:
   - **Maximum font scale**: `fMax = 1.0f + 0.16f * tallness` (clamped at `1.16×`: `smallBase` `12.5 / 9.5 / 11.5 / 9.0` → **`14.5 / 11.0 / 13.5 / 10.5`**, session icon `8.5 → 10.0dp`, capsule min width `43 → 50dp`, rounded to clean `0.5dp` font steps via `round(x * 2) / 2`).
   - **Capsule height (`capHeight`)**: `baseCapHeight + roundHalf(3.5f * tallness)` (`13.5 → 15.5dp` at `260dp`, `13.5 → 17.0dp` at `300–360dp`). When `style.capHeight >= 15.5f` (and not unavailable `tier == 0`), use the existing `regularCap` (`cap_*`, `5dp` corner radius) drawable instead of `small_*` (`4dp`) — zero new drawables.
   - **Price-to-capsule bottom padding (`pricePad`)**: `0dp` when `tallness < 0.15`, `1.0dp` when `0.15 <= tallness < 0.50`, `1.5dp` when `tallness >= 0.50` (applied via `setViewPadding(R.id.price, 0, 0, 0, (style.pricePad * density).roundToInt())`, unifying with `4×4`'s existing `1dp` pad).
   - **Candidate ladder construction when `tallness >= 0.15`**:
     - Step `s` from `round2(fMax)` down to `1.04` in `0.04` decrements (at most 4 steps: e.g. `1.16, 1.12, 1.08, 1.04`).
     - Prepend scaled `T0(s)` (`showSessionChange = true`, based on `smallBase` with `sparkWidth = 28`) followed by scaled `T1(s)` (`showSessionChange = false`, based on `smallBase` with `sparkWidth = 28`), then append the standard `smallStyles` (`L0..L5`, with `capHeight` & `pricePad` vertical polish applied) as guaranteed horizontal fallbacks.
     - **Important `sessionLine` contract preservation**: Add `val showSessionChange: Boolean = false` to `RowStyle` (`true` on `T0(*)` and `L0`, `false` on `T1(*)` and `L1..L5`), and pass `if (style.showSessionChange) 0 else 1` to `sessionLine(quote, schedule, level)`. This prevents prepended tall candidates from shifting the index `0` check and keeps `WidgetSessionLineTest` 100% green without changing `sessionLine`'s signature.
   - **Proportional Sparkline Expansion (never boxy, never overflows)**:
     - Target ceiling when `tallness > 0`:
       `maxSparkW = (28 + 12 * tallness).roundToInt()` (`28 → 40dp`)
       `maxSparkH = (15 + 6 * tallness).roundToInt()` (`15 → 21dp`, base ratio `1.87:1`–`1.90:1`).
     - After selecting the winning candidate (`need <= fit.symbolPx`), expand `sparkWidth` into spare horizontal space up to `maxSparkW` (same `extra` mechanism already in `WidgetFit.kt:76-78`).
     - Set `sparkHeight`:
       - If `tallness == 0f`: keep `style.sparkHeight` verbatim (100% identical to Round 8c).
       - If `tallness > 0f`: `maxOf(style.sparkHeight, minOf(maxSparkH, maxOf((finalSparkW * 15f / 28f).roundToInt(), (finalSparkW / 1.55f).toInt())))`.
       - This guarantees every tall-row sparkline stays sleek and proportional (aspect ratio `1.55:1`–`1.93:1`): narrow-tall `168×260` Extended gets `29×18dp` (`1.61:1`), `168×260` Regular gets `35×19dp` (`1.84:1`), and `220×360` gets `39×21dp` Extended / `40×21dp` Regular (`1.86–1.90:1`).

### 2.2 Vertical Overflow Proof

Maximum right-column content height occurs at `tallness = 1.0` (`rowHeight >= 56.0dp`, `T0/T1(1.16)`):
- `price` (`13.5dp` SemiBold, `includeFontPadding="false"`, Roboto `1.172×` = `15.8dp`) + `pricePad` (`1.5dp`) + `capHeight` (`17.0dp`) = **`34.3dp`**.
- Against `rowHeight >= 56.0dp`, vertical spare is **`>= 21.7dp`** (`~10.8dp` above and below).
- At `168×260` (`rowHeight = 48.0dp`, `t = 0.62`): `rightH = 29.3dp` (Ext) / `31.6dp` (Reg) → **`16.4–18.7dp` vertical spare**.
- Left column single-line `symbol` (`<= 14.5dp`, `LH <= 17.0dp`) and `session_icon` (`<= 10.0dp`) always fit with `> 30dp` vertical spare.
- Even on `110×260` (extreme `minWidth` + tall height, L5-stacked fallback with 4-digit prices): `sparkHeight (11) + 1 + session LH (10) = 22dp << 48dp` → zero vertical or horizontal clip.

---

## 3. Complete `2×2` Font Scaling & Geometry Table (Cover, Inner & Fold-Tall Windows)

Default watchlist (`VOO QQQ IBKR NVDA SPCX AMD AAPL GOOG AMZN META TSLA`, 3-digit prices, widest 4-char symbol `AMZN`). Widths verified from calibrated Roboto Medium/SemiBold/Bold `hmtx` metrics (`COMPLEX_UNIT_DIP`). All Extended rows retain their tinted vector session icon left of the full-precision extended price (`color.text.secondary`) inside the right-aligned `R.id.session_col`.

### 3.1 `2×2` Extended Sessions (Overnight / Pre-Market / After Hours)

| Window (`W×H dp`, `R`) | Inner `dp` | Rows × `rowH` (`extra`) | `t` | Tier | Fonts (`sym / sess / price / %`) | Icon (`dp`) · `sessCol` | `%` Capsule (`W×H`, `pPad`) | Sparkline (`W×H`, ratio) | Gaps `g1/g2/g3` | `slot / need` | `rightH` |
|---|---|---|---|---|---|---|---|---|---|---|---|
| **Reference (Pixel)** `168×162` (`R=24`) | `144` | **5 × `29.0dp`** (`1.0`) | `0.00` | **L3** | `11.0 / 8.5 / 10.5 / 8.0` | `7.5` · `36` | `36×13.5` (`0`) | `28×15` (`1.87`) | `2/3/3` | `36 / 33` | `25.8` |
| **Reference (One UI)** `168×162` (`R=28`) | `142` | **5 × `28.5dp`** (`1.5`) | `0.00` | **L3** | `11.0 / 8.5 / 10.5 / 8.0` | `7.5` · `36` | `36×13.5` (`0`) | `28×15` (`1.87`) | `2/3/3` | `34 / 33` | `25.8` |
| **Cover `5×6`** `132×140` (`R=28`) | `108` | **4 × `30.5dp`** (`0.5`) | `0.00` | **L5** | `8.5 / 7.5 / 8.5 / 7.0` | `7.0` · `32` | `28×13.0` (`0`) | `17×13` (`1.31`) | `1/2/2` | `26 / 26` | `23.0` |
| **Cover tall `5×6`** `132×200` (`R=28`) | `108` | **5 × `36.0dp`** (`2.0`) | `0.05` | **L5** | `8.5 / 7.5 / 8.5 / 7.0` | `7.0` · `32` | `28×13.0` (`0`) | `17×13` (`1.31`) | `1/2/2` | `26 / 26` | `23.0` |
| **Cover tall `5×6`** `132×240` (`R=28`) | `108` | **5 × `44.0dp`** (`2.0`) | `0.43` | **L5** | `8.5 / 7.5 / 8.5 / 7.0` | `7.0` · `32` | `28×14.5` (`1.0`) | `17×13` (`1.31`) | `1/2/2` | `26 / 26` | `25.5` |
| **Cover `4×5`** `152×180` (`R=28`) | `128` | **5 × `32.0dp`** (`2.0`) | `0.00` | **L4** | `10.0 / 8.0 / 10.0 / 8.0` | `7.5` · `34` | `33×13.0` (`0`) | `25×14` (`1.79`) | `2/2/2` | `30 / 30` | `24.7` |
| **Cover tall `4×5`** `152×240` (`R=28`) | `128` | **5 × `44.0dp`** (`2.0`) | `0.43` | **L4** | `10.0 / 8.0 / 10.0 / 8.0` | `7.5` · `34` | `33×14.5` (`1.0`) | `25×16` (`1.56`) | `2/2/2` | `30 / 30` | `27.2` |
| **Inner portrait** `168×200` (`R=28`) | `142` | **5 × `36.0dp`** (`2.0`) | `0.05` | **L3** | `11.0 / 8.5 / 10.5 / 8.0` | `7.5` · `36` | `36×13.5` (`0`) | `29×15` (`1.93`) | `2/3/3` | `33 / 33` | `25.8` |
| **Inner landscape** `196×156` (`R=28`) | `170` | **4 × `34.5dp`** (`0.5`) | `0.00` | **L1** | `12.5 / 9.5 / 11.5 / 9.0` | `8.5` · `40` | `43×13.5` (`0`) | `28×15` (`1.87`) | `4/5/5` | `45 / 38` | `27.0` |
| **Fold-tall `260`** `168×260` (`R=28`) | `142` | **5 × `48.0dp`** (`2.0`) | `0.62` | **L3** | `11.0 / 8.5 / 10.5 / 8.0` | `7.5` · `36` | `36×15.5` (`1.5`) | `29×18` (`1.61`) | `2/3/3` | `33 / 33` | `29.3` |
| **Fold-tall `300`** `196×300` (`R=28`) | `170` | **5 × `56.0dp`** (`2.0`) | `1.00` | **T1(1.04)**\* | `13.0 / 10.0 / 12.0 / 9.5` | `9.0` · `43` | `45×17.0` (`1.5`) | `29×18` (`1.61`) | `4/5/5` | `39 / 39` | `32.6` |
| **Very tall `360`** `220×360` (`R=28`) | `194` | **5 × `68.0dp`** (`2.0`) | `1.00` | **T1(1.16)** | `14.5 / 11.0 / 13.5 / 10.5` | `10.0` · `47` | `50×17.0` (`1.5`) | `39×21` (`1.86`) | `4/5/5` | `44 / 44` | `34.3` |

*\*Note on `196×300` Extended:* `T1(1.04)` sits at exact width (`39/39dp` slot/need). On OEM fonts whose Bold metrics run 1–2% wider than reference Roboto, `WidgetFit` automatically steps down one candidate to `L1` (`12.5 / 9.5 / 11.5 / 9.0`, icon `8.5`, capsule `43×17.0`, expanded sparkline `35×19dp`, `38/38dp`), preserving zero ellipsis and full vertical polish.

### 3.2 `2×2` Regular Hours (No Session Column — `session_col` `GONE`)

| Window (`W×H dp`, `R`) | Rows × `rowH` (`extra`) | `t` | Tier | Fonts (`sym / price / %`) | `%` Capsule (`W×H`, `pPad`) | Sparkline (`W×H`, ratio) | `slot / need` | `rightH` |
|---|---|---|---|---|---|---|---|---|
| **Reference (Pixel)** `168×162` (`R=24`) | **5 × `29.0dp`** (`1.0`) | `0.00` | **L0** | `12.5 / 11.5 / 9.0` | `43×13.5` (`0`) | `28×15` (`1.87`) | `63 / 38` | `27.0` |
| **Reference (One UI)** `168×162` (`R=28`) | **5 × `28.5dp`** (`1.5`) | `0.00` | **L0** | `12.5 / 11.5 / 9.0` | `43×13.5` (`0`) | `28×15` (`1.87`) | `61 / 38` | `27.0` |
| **Cover `5×6`** `132×140` (`R=28`) | **4 × `30.5dp`** (`0.5`) | `0.00` | **L3** | `11.0 / 10.5 / 8.0` | `36×13.5` (`0`) | `28×15` (`1.87`) | `38 / 33` | `25.8` |
| **Cover tall `5×6`** `132×200` (`R=28`) | **5 × `36.0dp`** (`2.0`) | `0.05` | **L3** | `11.0 / 10.5 / 8.0` | `36×13.5` (`0`) | `29×15` (`1.93`) | `37 / 33` | `25.8` |
| **Cover tall `5×6`** `132×240` (`R=28`) | **5 × `44.0dp`** (`2.0`) | `0.43` | **L3** | `11.0 / 10.5 / 8.0` | `36×15.0` (`1.0`) | `33×18` (`1.83`) | `33 / 33` | `28.3` |
| **Cover `4×5`** `152×180` (`R=28`) | **5 × `32.0dp`** (`2.0`) | `0.00` | **L0** | `12.5 / 11.5 / 9.0` | `43×13.5` (`0`) | `28×15` (`1.87`) | `47 / 38` | `27.0` |
| **Cover tall `4×5`** `152×240` (`R=28`) | **5 × `44.0dp`** (`2.0`) | `0.43` | **T0(1.04)** | `13.0 / 12.0 / 9.5` | `45×15.0` (`1.0`) | `33×18` (`1.83`) | `40 / 39` | `30.1` |
| **Inner portrait** `168×200` (`R=28`) | **5 × `36.0dp`** (`2.0`) | `0.05` | **L0** | `12.5 / 11.5 / 9.0` | `43×13.5` (`0`) | `29×15` (`1.93`) | `60 / 38` | `27.0` |
| **Inner landscape** `196×156` (`R=28`) | **4 × `34.5dp`** (`0.5`) | `0.00` | **L0** | `12.5 / 11.5 / 9.0` | `43×13.5` (`0`) | `28×15` (`1.87`) | `89 / 38` | `27.0` |
| **Fold-tall `260`** `168×260` (`R=28`) | **5 × `48.0dp`** (`2.0`) | `0.62` | **T0(1.10)** | `14.0 / 12.5 / 10.0` | `47×15.5` (`1.5`) | `35×19` (`1.84`) | `50 / 42` | `31.6` |
| **Fold-tall `300`** `196×300` (`R=28`) | **5 × `56.0dp`** (`2.0`) | `1.00` | **T0(1.16)** | `14.5 / 13.5 / 10.5` | `50×17.0` (`1.5`) | `40×21` (`1.90`) | `70 / 44` | `34.3` |
| **Very tall `360`** `220×360` (`R=28`) | **5 × `68.0dp`** (`2.0`) | `1.00` | **T0(1.16)** | `14.5 / 13.5 / 10.5` | `50×17.0` (`1.5`) | `40×21` (`1.90`) | `94 / 44` | `34.3` |

### 3.3 4-Digit Price Stress Check (`1234.56`, Extended)

- `168×260`: automatically drops one horizontal ladder step to `L4` (`10.0 / 8.0 / 10.0 / 8.0`, `cap 33×15.0`, `spark 29×18`, `slot 30/30`) — full-precision cents, icon, sparkline, zero ellipsis.
- `196×300`: drops to `L1` (`12.5 / 9.5 / 11.5 / 9.0`, `cap 43×17.0`, `spark 28×18`, `slot 38/38`).
- `220×360`: stays at **`T1(1.16)`** (`14.5 / 11.0 / 13.5 / 10.5`, `cap 50×17.0`, `spark 31×20`, `slot 44/44`).
- `110×260` (minimum resize width + tall): uses Round 8c `L5-stacked` (`spark 28×11` with `[icon 7dp] 1234.56` directly underneath, `5 × 48.0dp`), zero overflow.

---

## 4. Launcher Option, Orientation & `TickerService` Consistency Design

### 4.1 Why `RemoteViews` `ListView` Row Height Requires Accurate Bounds

Inside `widget.xml`, `R.id.ticker_list` has `layout_height="0dp" layout_weight="1"` inside a `match_parent` card, while `TickerService` receives `(width, height)` as static `Intent` extras baked into `frame()`. Android `RemoteViews` cannot measure `ListView`'s runtime height dynamically inside `RemoteViewsFactory`, nor can it clear `layout_weight` via `setViewLayoutHeight`. Therefore, **5 exact whole rows with zero peek and zero empty band occur if and only if the selected `frame()`'s `(width, height)` matches the host view's actual rendered `(widthDp, heightDp)`**.

### 4.2 Defensively Resolving `AppWidgetManager` Options (`resolveWidgetBounds`)

Replace `StockWidget.kt:153-163` with a pure, unit-testable helper `resolveWidgetSizes(options: Bundle, size: WidgetSize, sdkInt: Int)`:

1. **Sanitize & normalize `MIN` / `MAX` (defeats swapped or zero Samsung One UI values)**:
   - Provider defaults when a field is missing or `< 60dp`:
     - `Small`: `(132, 140)`
     - `Medium`: `(268, 140)`
     - `Large`: `(268, 292)`
   - Read all four raw ints: `rawMinW`, `rawMaxW`, `rawMinH`, `rawMaxH`.
   - Collect valid (`>= 60`) widths `ws = listOf(rawMinW, rawMaxW).filter { it >= 60 }` and heights `hs = listOf(rawMinH, rawMaxH).filter { it >= 60 }`.
   - `loW = ws.minOrNull() ?: defaultW`, `hiW = ws.maxOrNull() ?: loW`
   - `loH = hs.minOrNull() ?: defaultH`, `hiH = hs.maxOrNull() ?: loH`
   - **Correct orientation pairing** (fixing the Round 8c `(MIN_WIDTH, MIN_HEIGHT)` portrait bug):
     - **Portrait cell**: `Cell(loW, hiH, size)` (narrower width × taller height).
     - **Landscape cell**: `Cell(hiW, loH, size)` (wider width × shorter height).
     - *(Notice: even if Samsung swaps `MIN` and `MAX`, `min`/`max` normalization recovers the exact same `(loW, hiH)` and `(hiW, loH)` pairs!)*

2. **API 31+ (`RemoteViews(Map<SizeF, RemoteViews>)`) — Key Selection Strategy**:
   - Read `OPTION_APPWIDGET_SIZES` (filtering `width >= 60f && height >= 60f`).
   - **Case A — `OPTION_APPWIDGET_SIZES` is non-empty** (standard Android 12–16 / Fold 8):
     - Start with every distinct valid `SizeF` reported in `OPTION_APPWIDGET_SIZES` (exact keys guarantee a `0dp`-error hit in `AppWidgetHostView.getRemoteViewsToApply`).
     - Merge normalized portrait `SizeF(loW.toFloat(), hiH.toFloat())` and landscape `SizeF(hiW.toFloat(), loH.toFloat())` **only when** their height is `>= minReportedH` and no existing key is within `±3dp` on both axes (fixes stale `OPTION_APPWIDGET_SIZES` after fold/unfold when `MIN/MAX` updated first).
     - **Do NOT inject synthetic keys strictly shorter than the reported portrait height** at the same width `loW`: AOSP `RemoteViews.getRemoteViewsToApply(context, actualSize)` prefers keys satisfying `key.w <= actual.w + 1 && key.h <= actual.h + 1`; an unrelated shorter key at `loW` could hijack a host view rendered just `3–4dp` shorter than reported due to One UI host margins!
     - **Defensive above-max tall anchors for `WidgetSize.Small` (`2×2`) ONLY**:
       Let `maxH = keys.maxOf { it.height }` and `anchorW = minOf(loW.toFloat(), keys.minOf { it.width })`.
       Append safety anchors `SizeF(anchorW, h)` for `h ∈ listOf(200f, 220f, 250f, 280f, 320f, 360f)` where `h >= maxH + 20f` (staying well within the `.take(16)` cap; typical map size = **4–8 entries**, `~10–16 KB` Parcelable with zero bitmaps). Including `200f` specifically protects tall cover cells (`~200–240dp`) if One UI under-reports cover height as `140–180dp`.
       - If the launcher reported the real height accurately → `h > actualH`, so `AppWidgetHostView` ignores the anchors and hits the exact reported `SizeF` (`0dp` error).
       - If Samsung One UI under-reported height (e.g., reported `132×140` on cover while rendering `132×225`, or `168×200` on inner while rendering `168×265`) → `AppWidgetHostView` inspects its **live actual view size**, automatically selects the nearest anchor (`132×220` or `168×250`), preventing 6–7 dense rows even with stale options!
   - **Case B — `OPTION_APPWIDGET_SIZES` is empty** (broken host / stacked widget / legacy bind):
     - Seed the map with normalized portrait `SizeF(loW, hiH)` and landscape `SizeF(hiW, loH)` (deduplicated), PLUS the same defensive above-max tall anchors for `WidgetSize.Small` (`200, 220, 250, 280, 320, 360` where `>= hiH + 20f`).

3. **API 26–30 (`Build.VERSION.SDK_INT < 31`)**:
   - When `portraitCell == landscapeCell`, return `frame(context, id, portraitCell, state, dark)`.
   - Otherwise return `RemoteViews(frame(context, id, landscapeCell, state, dark), frame(context, id, portraitCell, state, dark))` (Android's native 2-orientation `RemoteViews(landscape, portrait)` constructor!), so rotation swaps cleanly without waiting for an `onAppWidgetOptionsChanged` broadcast.

### 4.3 Frame Padding ↔ `TickerService` Consistency

- Each entry in `RemoteViews(Map<SizeF, RemoteViews>)` calls `frame(context, id, Cell(it.width.roundToInt(), it.height.roundToInt(), size), state, dark)` — note `roundToInt()` rather than `.toInt()` truncation so `259.6f` doesn't lose `1dp`!
- Both `frame()` and `WidgetRowSet` run the exact same `Cell.rowPixels(extended, density)` and `Cell.rowHeight(extended)`.
- **Fold Cover ↔ Inner `densityDpi` cache invalidation fix**:
  Update `TickerService`'s Intent `data` URI (`StockWidget.kt:228`) to include `densityDpi`:
  ```kotlin
  val dpi = context.resources.displayMetrics.densityDpi
  data = Uri.parse("marketviewer://widget/$id/${cell.width}/${cell.height}/$dpi/$dark/${state.settings.invert}/${locale.toLanguageTag()}")
  ```
  On Galaxy Z Fold, folding/unfolding can change `densityDpi` (e.g., `420dpi` cover vs `380dpi` inner) while keeping a similar dp dimension; including `$dpi` in the URI guarantees `RemoteViewsService` immediately discards stale pixel-sized `RemoteViewsFactory` caches and re-renders bitmaps/rows at the new screen density.

### 4.4 Failure Modes & Mitigations

| Failure Mode | Mechanism | Mitigation in Round 8d | Residual Risk |
|---|---|---|---|
| **1. Real Fold 8 cell taller than simulated (`215–360dp`)** | Uncapped `visibleRows` gave 7–12 rows; `40dp` cap would leave huge empty bands | Cap `Small` at `5` rows + uncap `rowHeight` on `Small` (`0–2.5dp` total remainder) | None when launcher reports true size |
| **2. Empty `OPTION_APPWIDGET_SIZES` in portrait** | Old code used `(MIN_WIDTH, MIN_HEIGHT)` = portrait width × landscape height → `7` rows in portrait | Normalize `MIN/MAX` → portrait `(loW, hiH)`, landscape `(hiW, loH)` + API < 31 `RemoteViews(land, port)` | None |
| **3. Samsung swaps `MIN` and `MAX` or sends `0`** | Raw `MIN > MAX` or `MAX == 0` breaks orientation pairing | `lo = minOfValid(min, max)`, `hi = maxOfValid(min, max)` with provider fallbacks | If launcher sends identical wrong values in both `MIN` and `MAX`, falls back to tall safety anchors (#4) |
| **4. Launcher under-reports height in both `SIZES` and `MAX_HEIGHT`** | Host renders `H_actual > H_reported` (e.g., `132×225` vs `132×140` on cover, or `168×265` vs `168×200` on inner) | Above-max tall anchors on `Small` (`200/220/250/280/320/360`) let `AppWidgetHostView` pick the nearest anchor from live host dimensions | Up to `15–29dp` bottom residual if `H_actual` falls between anchors (`< rowH`, so at most a partial peek of row 6, never 6–7 full rows); `MVWidgetSize` logcat lets us inspect real Fold 8 `SizeF` |
| **5. Host renders slightly shorter (`2–6dp`) than reported `SizeF`** | One UI internal widget padding trims a few dp from reported `SizeF` | Do NOT add shorter synthetic keys at `loW`; exact key stays selected; vertical content height (`25.8–34.3dp`) sits well inside `rowH` (`28.5–68dp`) | At most `2–6dp` trim on row 5's bottom empty padding (never clips text at `rowH >= 36dp`) |
| **6. Fold hinge flip changes `densityDpi` at same dp size** | Cached `RemoteViewsFactory` keeps old `density` pixel heights | Add `$dpi` to `TickerService` Intent `data` URI | Transient 1-frame mismatch only if launcher delays `onAppWidgetOptionsChanged` |
| **7. One UI system font scale > 1.0** | Large accessibility font setting inflates `sp` text | Already immune: all row text uses `TypedValue.COMPLEX_UNIT_DIP` | None |
| **8. Short (`1–4`) or empty (`0`) watchlist** | Fewer than 5 tickers in DataStore | `ListView` shows `entries.size` rows at `rowHeight` (empty card space below, scroll pill `GONE`); empty watchlist shows `widget_footer.xml` placeholder | Expected & unchanged from Round 8c |
| **9. User manually stretches `2×2` to `maxResizeHeight = 480dp`** | `widget_small.xml` allows vertical resize up to `480dp` | Still capped at 5 rows (`92dp` each), typography clamped at `t = 1.0` (`14.5 / 11.0 / 13.5 / 10.5`, spark `40×21`) — zero overflow | Intentional per 5-row cap contract; users wanting 8–12 rows use `4×4` |

---

## 5. Debug-Only Logcat Tag Spec (`MVWidgetSize`)

Because we cannot read Zhuo's physical Fold 8 launcher options from here, add a lightweight, **strictly debug-only** logcat diagnostic so real `AppWidgetManager` options can be captured in seconds via `adb`.

### 5.1 Guard & Build-Config Note

`src/android/app/build.gradle.kts` currently sets `buildFeatures { compose = true }` (without `buildConfig = true`). Use a zero-Gradle-change runtime debuggable check:

```kotlin
private const val WIDGET_SIZE_TAG = "MVWidgetSize"

private fun Context.isDebuggable(): Boolean =
    (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
```

- Evaluates `true` on `debug` builds and `false` on `release` builds (zero release logcat output, zero Gradle changes required; optionally, `buildConfig = true` + `BuildConfig.DEBUG` may be used if R8 dead-code elimination is desired).

### 5.2 Call Sites & Exact Log Format (`Log.d`)

Log one single-line key=value record via `android.util.Log.d(WIDGET_SIZE_TAG, ...)` (never log ticker symbols, prices, or user portfolio data):

1. **`StockWidget.onAppWidgetOptionsChanged(context, manager, id, options)`** (`trigger=optionsChanged`):
   Logs the raw incoming `options` Bundle immediately before `redraw(context)`.
2. **`StockWidget.updateAll(context, state)`** (`trigger=updateAll`):
   Logs raw `manager.getAppWidgetOptions(id)` plus the resolved `(WxH->rowsxrowHdp)` list passed into `RemoteViews`.
3. **`TickerService.onGetViewFactory(intent)`** (`trigger=factory`):
   Logs the exact `width`, `height`, `size`, `dpi`, `radius`, `visibleRows`, `rowHeight` received by the collection adapter so any frame↔adapter mismatch is immediately visible.

**Canonical line formats:**
```text
D/MVWidgetSize: trigger=optionsChanged id=14 provider=SmallWidget orient=PORTRAIT(1) dpi=420 density=2.625 radius=28.0dp min=168x156 max=196x260 sizes=[168.0x260.0, 196.0x156.0]
D/MVWidgetSize: trigger=updateAll id=14 provider=SmallWidget orient=PORTRAIT(1) dpi=420 density=2.625 radius=28.0dp min=168x156 max=196x260 sizes=[168.0x260.0, 196.0x156.0] resolved=[168x260->5x48.0dp, 196x156->4x34.5dp, 168x280->5x52.0dp, 168x320->5x60.0dp, 168x360->5x68.0dp]
D/MVWidgetSize: trigger=factory size=Small cell=168x260 dpi=420 density=2.625 radius=28.0dp rows=5 rowH=48.0dp
```

### 5.3 Field Dictionary & `adb` Commands

| Field | Source | Purpose |
|---|---|---|
| `trigger` | `optionsChanged` \| `updateAll` \| `factory` | Distinguishes launcher callback vs app redraw vs adapter bind |
| `id` | `appWidgetId` | Tracks individual widget instances across cover/inner screens |
| `provider` | `provider.shortClassName` (`SmallWidget` / `MediumWidget` / `LargeWidget`) | Identifies widget family |
| `orient` | `PORTRAIT(1)` / `LANDSCAPE(2)` / `UNDEFINED(0)` from `resources.configuration.orientation` | Verifies orientation reported to widget process |
| `dpi` / `density` / `radius` | `displayMetrics.densityDpi`, `density`, `context.radiusDp()` | Exposes Fold cover↔inner DPI and One UI corner radius differences |
| `min` / `max` | Raw `OPTION_APPWIDGET_MIN_WIDTH`×`MIN_HEIGHT` and `MAX_WIDTH`×`MAX_HEIGHT` | Exposes swapped, zero, or stale One UI options before normalization |
| `sizes` | Raw `OPTION_APPWIDGET_SIZES` list (`[]` if null/empty or API < 31) | Reveals exact `SizeF` list One UI sends |
| `resolved` | Final `Cell` keys with `visibleRows`×`rowHeight` | Confirms exact row count & pitch generated for every map entry |

**Capture commands on physical Fold 8:**
```bash
# Dump recent widget size events after unlocking / folding / unfolding:
adb logcat -d -s MVWidgetSize:D

# Live stream while folding, unfolding, rotating, or resizing the 2x2 widget:
adb logcat -s MVWidgetSize:D
```

**Idle impact:** Zero. Logs fire strictly inside existing widget lifecycle/update paths (no timers, no coroutines, no Compose invalidations).

---

## 6. `2×4` and `4×4` Tall Fold-Like Analysis (Report Only — Default: Do Not Change)

Using Round 8c's exact formulas (`minPitch = 28.5dp` on `2×4`, `33.5dp` on `4×4`, `maxWholeRowDp = 40.0dp`, `R = 28dp` One UI `v = 8dp`):

### 6.1 `2×4` (`MediumWidget`) at Standard & Tall Fold-Like Sizes

*(No header, no footer — Extended and Regular counts/heights are identical.)*

| Window (`W×H dp`, `R=28`) | `available` | Visible Rows | `rowH` | `extra` (`vPad`) | Width Tier & Fonts | Assessment |
|---|---|---|---|---|---|---|
| Cover `5×6` `268×140` | `124.0dp` | **4 whole** | `30.5dp` | `0.5dp` (`8.2dp`) | L0/L1, spark `48×17` | Compact, clean |
| One UI ref `336×162` | `146.0dp` | **5 whole** | `28.5dp` | `1.5dp` (`8.8dp`) | L0, spark `54×18` | Balanced |
| Inner portrait `344×200` | `184.0dp` | **6 whole** | `30.0dp` | `1.5dp` (`8.8dp`) | L0, spark `54×18` | Clean dashboard list |
| **Fold-tall `344×240`** | `224.0dp` | **7 whole** | `31.5dp` | `0.5dp` (`8.2dp`) | L0 (`13.5/10.5/12/9.5`), spark `54×18` | Readable; full horizontal breathing room (`slot = 105dp`) |
| **Fold-tall `344×260`** | `244.0dp` | **8 whole** | `30.0dp` | `0.5dp` (`8.2dp`) | L0 (`13.5/10.5/12/9.5`), spark `54×18` | Dense vertically, but wide (`344dp`) and legible |
| **Very tall `396×300`** | `284.0dp` | **9 whole** | `31.0dp` | `1.0dp` (`8.5dp`) | L0 (`13.5/10.5/12/9.5`), spark `54×18` | Clean wide list; 0 half rows |

### 6.2 `4×4` (`LargeWidget`) at Standard & Tall Fold-Like Sizes

*(Keeps `27.5dp` header + `16.5dp` extended bottom caption bar.)*

| Window (`W×H dp`, `R=28`) | Extended (`avail` → rows × `rowH`, `extra`) | Regular (`avail` → rows × `rowH`, `extra`) | Assessment |
|---|---|---|---|
| One UI ref `336×346` | `286.0dp` → **8 × `35.0dp`** (`2.5dp`) | `302.5dp` → **9 × `33.0dp`** (`1.5dp`) | Clean 2-line rows (symbol + company) |
| Inner portrait `344×408` | `348.0dp` → **10 × `34.0dp`** (`3.5dp`) | `364.5dp` → **10 × `36.0dp`** (`0.0dp`) | Shows nearly entire default watchlist (11 tickers) |
| **Fold-tall `344×460`** | `400.0dp` → **11 × `35.5dp`** (`4.5dp`) | `416.5dp` → **12 × `34.0dp`** (`3.0dp`) | Fits all 11 default tickers with zero scrolling |
| **Fold-tall `344×520`** | `460.0dp` → **13 × `34.5dp`** (`5.5dp`) | `476.5dp` → **14 × `33.5dp`** (`1.0dp`) | Full-watchlist glance card; comfortable `33.5–34.5dp` pitch |
| **Very tall `396×560`** | `500.0dp` → **14 × `35.0dp`** (`3.5dp`) | `516.5dp` → **15 × `33.5dp`** (`7.0dp`) | Still whole rows, zero clipping |

### 6.3 Recommendation (`2×4` and `4×4`)

- **`4×4` (`LargeWidget`): DO NOT CHANGE row counts.** Showing 11–14 whole 2-line rows (`33.5–35.5dp` pitch with company names, header, and footer) on a `344×520dp` unfolded Fold canvas is the exact purpose of the Large watchlist widget — users see their entire watchlist at a glance without scrolling.
- **`2×4` (`MediumWidget`): DO NOT CHANGE row counts by default.** Although `2×4` shares the `28.5dp` pitch floor with `2×2` and reaches 8 rows at `344×260dp`, it is **2.4× wider** than `2×2` (`344dp` vs `168dp`), stays at crisp **L0** typography (`13.5 / 10.5 / 12.0 / 9.5`) with full extended `%`, `54×18dp` sparklines, and `105dp` symbol slack — so 7–8 rows read cleanly as a wide strip rather than a cramped narrow stack.
  - *Follow-up note:* Once `MVWidgetSize` logcat reveals the real Fold 8 `2×4` height, if Zhuo places a `2×4` on the same `~260dp` 2-row grid and prefers visual row-count parity with the 5-row `2×2` beside it, capping `Medium` at `6` (or `5`) rows is a trivial one-line follow-up later.
- **Shared benefit:** Both `2×4` and `4×4` automatically receive §4's `updateAll()` option-normalization fix (preventing portrait `(MIN_WIDTH, MIN_HEIGHT)` mismatch) and §5's `MVWidgetSize` debug logcat.

---

## 7. Implementation Checklist & Comprehensive Test Plan

### 7.1 Implementation Touchpoints (For Dev Implementation — Not Edited Here)

1. **`StockWidget.kt`**:
   - `Cell.visibleRows(extended)`: cap `WidgetSize.Small` at `5`.
   - `Cell.rowHeight(extended)`: remove `40.0f` upper cap on `WidgetSize.Small` (`Float.MAX_VALUE`), keep `40.0f` on `Medium`/`Large`.
   - Extract `internal fun resolveWidgetSizes(options: Bundle, size: WidgetSize, sdkInt: Int): List<SizeF>` (plus portrait/landscape pair for API < 31) with swapped/zero `MIN/MAX` normalization and defensive above-max tall anchors for `Small` (§4.2).
   - Update `updateAll()` to use `resolveWidgetSizes`, `roundToInt()` for `SizeF → Cell`, and `RemoteViews(landscape, portrait)` on API < 31.
   - Include `$dpi` in `TickerService` Intent `data` URI (§4.3).
   - Bind `R.id.price` bottom padding from `fit.style.pricePad`, and select `regularCap` (`5dp` radius) when `fit.style.capHeight >= 15.5f` (except unavailable `tier == 0`).
   - Add debug-only `MVWidgetSize` logging in `onAppWidgetOptionsChanged`, `updateAll`, and `TickerService.onGetViewFactory` (§5).
2. **`WidgetFit.kt`**:
   - Add `val showSessionChange: Boolean = false` and `val pricePad: Float = 0f` to `RowStyle` (`smallStyles[0]` and `Medium/Large` index `0` set `showSessionChange = true`; `Large` sets `pricePad = 1f`).
   - Update `Cell.fit(entries: List<WidgetEntry>, density: Float, rowHeight: Float = rowHeight(true))`: compute `tallness` on `Small`, prepend `T0(s)` / `T1(s)` candidates when `tallness >= 0.15`, apply `capHeight` & `pricePad` vertical polish, expand `sparkWidth` up to `maxSparkW` and compute proportional `sparkHeight` when `tallness > 0` (§2.1).
   - Pass `if (fit.style.showSessionChange) 0 else 1` into `sessionLine(...)` in `WidgetFit.kt` and `StockWidget.kt`.

### 7.2 Unit Tests (`tests/android/unit/`)

1. **New `WidgetSizingTest.kt` (JVM)**:
   - **`smallCapsAtFiveWholeRowsAcrossAllHeights`**: sweep integer heights `110..480dp` at `R = 24dp` and `R = 28dp` (Extended & Regular):
     - `132×140` → `4` rows (`30.5dp`), `196×156` → `4` rows (`34.5dp`), `168×162` → `5` rows (`28.5/29.0dp`), `152×180` → `5` rows (`32.0dp`).
     - **Tall cover cases**: `132×200` → `5` rows (`36.0dp`), `132×240` → `5` rows (`44.0dp`), `152×240` → `5` rows (`44.0dp`).
     - **Tall inner cases**: `168×200` → `5` rows (`36.0dp`), `168×260` → `5` rows (`48.0dp`), `196×300` → `5` rows (`56.0dp`), `220×360` → `5` rows (`68.0dp`), `220×480` → `5` rows (`92.0dp`).
     - Assert `visibleRows(ext) <= 5` for every height, `visibleRows(true) == visibleRows(false)`, and `0f <= extra < 2.5f` (`extra = available - count * rowHeight - (count - 1) * 0.5f`).
   - **`mediumAndLargeKeepUncappedRowCounts`**: assert `2×4` `344×260` → `8` rows (`30.0dp`) and `4×4` `344×520` → `13` ext / `14` reg rows (unchanged).
   - **`resolveWidgetSizesHandlesSamsungQuirks`**:
     - Empty `OPTION_APPWIDGET_SIZES` + `(MIN=168×156, MAX=196×260)` → includes portrait `168×260` and landscape `196×156` (NEVER `168×156`!), plus above-max tall anchors (`280, 320, 360`) for `Small`.
     - Swapped `MIN`/`MAX` (`MIN=196×260, MAX=168×156`) → produces identical normalized portrait `168×260` and landscape `196×156`.
     - Zero/missing `MAX` (`MIN=168×200, MAX=0×0`) → gracefully uses `(168, 200)` + tall anchors (`220..360`).
     - Accurate `OPTION_APPWIDGET_SIZES = [168×260, 196×156]` → preserves exact keys, adds only `>= 280` tall anchors, injects **zero** keys shorter than `260` at width `168`.
     - Total keys always `<= 16`.
2. **Existing `WidgetSessionLineTest.kt`**: must pass with **zero changes** (verifies `sessionLine` L0–L5 contract preserved).

### 7.3 Instrumented Tests (`tests/android/instrumented/`)

1. **`WidgetPreviewTest.kt` (`denseRowsFitReferenceAndCoverCellsAtMdpiAndXxhdpi`)**:
   - Add **both** tall cover cells and Fold-tall inner cells to the cell list:
     - Tall cover: `Cell(132, 200, WidgetSize.Small)`, `Cell(132, 240, WidgetSize.Small)`, `Cell(152, 240, WidgetSize.Small)`
     - Tall inner: `Cell(168, 260, WidgetSize.Small)`, `Cell(196, 300, WidgetSize.Small)`, `Cell(220, 360, WidgetSize.Small)`
   - Assert for all six tall cells (cover + inner) at both `160dpi` and `480dpi`, in both Extended and Regular:
     - `count == 5` (strictly 5 whole rows!).
     - `assertEquals(list.height, lastWholeBottom)` (rows fill the list height evenly, zero bottom empty band, zero half row!).
     - `heights.max() - heights.min() <= 1` (every row has uniform pixel height ±1 px!).
     - `card.findViewById<View>(R.id.content).let { it.paddingTop + it.paddingBottom }` equals `2 * px(cell.top) + extraPadding` with `extraPadding <= ceil(2.5f * density)` (no big empty padding band!).
     - Zero clipping (`text.height >= text.layout.height`) and zero ellipsis (`getEllipsisCount(0) == 0`) on `symbol`, `session_quote`, `price`, `change`.
     - `R.id.session_icon` `VISIBLE` on active extended rows and `GONE` on `IBKR` with constant `chartEdges.size == 1` and `sessionEdges.size == 1`.
     - Sparkline proportional & monotonic: on `width >= 152` tall cells, `chart.width >= 24 * density`, `chart.height >= 15 * density`, `chart.width / chart.height.toFloat() in 1.45f..2.1f`; on narrow `132×200/240` Extended, `chart.width >= 16 * density` and `chart.height >= 13 * density` (`17×13`, never boxy); `220×360` symbol/price text sizes strictly larger than `168×162` reference (`>= 14.0dp` symbol on `220×360`).
   - Keep `132×140` asserting `4` whole rows, `196×156` asserting `4`, `168×162` asserting `5`, `152×180` asserting `5`, and update `168×200` from `6` → **`5`** whole rows!
2. **`HostedWidgetTest.kt`**:
   - Add (or extend) tall `SmallWidget` host cases for **both** cover (`MIN=132×140, MAX=152×240`, empty `OPTION_APPWIDGET_SIZES`, hosted in `132×240dp` / `152×240dp`) and inner (`MIN=168×156, MAX=196×260`, empty `OPTION_APPWIDGET_SIZES`, hosted in `168×260dp`): verify `ListView` shows **5** visible child rows filling the card cleanly on both screens (proving the portrait fallback bug is dead on both cover and inner displays!).
3. **`WidgetComparison.kt`**:
   - Add `"cover-tall-200"` (`132×200`), `"cover-tall-240"` (`152×240`), `"fold-tall-260"` (`168×260`), `"fold-tall-300"` (`196×300`), `"fold-tall-360"` (`220×360`) for visual capture & `geometry.tsv` verification (asserting `list.childCount == 5` and `list.height == list.getChildAt(4).bottom`).
4. **`IdleRedrawTest.kt`**:
   - Run unchanged; verify **`frames == 0`** across `list`, `detail`, and `pnl` (confirms zero idle impact from widget sizing or `MVWidgetSize` logging).

### 7.4 Full Verification Matrix

| Dimension | Required Coverage | Pass Criteria |
|---|---|---|
| **Windows (`2×2`)** | Reference `168×162` (`R=24/28`), Cover `5×6` `132×140`, **Cover tall `5×6` `132×200` & `132×240`**, Cover `4×5` `152×180`, **Cover tall `4×5` `152×240`**, Inner portrait `168×200`, Inner landscape `196×156`, **Fold-tall `168×260`**, **Fold-tall `196×300`**, **Very tall `220×360`** | `132×140` & `196×156` = **4 whole**; all others (including tall cover & tall inner) = **5 whole**; `lastWholeBottom == list.height`; `extraPadding <= 2.5dp`; zero corner clipping at `R = 28dp` |
| **Themes** | Dark (`#1C1C1E`) & Light (`#FFFFFF`) | WCAG AA contrast preserved; icons tinted per `session.tint(p)`; `5dp` capsule radius on `capH >= 15.5dp` |
| **Locales** | `en` (`Locale.US`) & `zh` (`zh-CN`) | Identical row counts & numeric alignment (`2×2` rows are locale-invariant symbols/icons/numbers; `4×4` header/caption verified in both `en` & `zh`) |
| **Sessions** | Overnight (`☾`), Pre-Market (`☀`), After Hours (`◐`), Regular (no `session_col`) | Session icon always left of full-precision extended price; `IBKR` empty slot keeps sparkline x constant; Regular hides `session_col` and scales tall-row fonts cleanly (`T0`) |
| **DPI & Density** | `160dpi` (`mdpi`), `480dpi` (`xxhdpi`) + Fold cover↔inner DPI switch | Uniform row pixel heights (`±1 px`), crisp vector icons & sparklines, zero stale factory cache |
| **Idle Redraw** | `IdleRedrawTest` (`list`, `detail`, `pnl`, 8s each) | **`0` frames rendered** on all screens |
| **Physical Fold 8** | `adb logcat -d -s MVWidgetSize:D` on debug APK | Logs raw `MIN/MAX`, `OPTION_APPWIDGET_SIZES`, `provider`, `orient`, `dpi`, `radius`, `resolved`; `2×2` visually shows **5 whole rows** on **both** cover and inner screens |

---

## 8. Mockups (`docs/design/mockups/`, `@2x` PNG in `png/`, `< 300 KB`)

| Mockup | Shows |
|---|---|
| [round8d-2x2-tall-overnight-dark](mockups/round8d-2x2-tall-overnight-dark.html) · [PNG](mockups/png/round8d-2x2-tall-overnight-dark.png) | Side-by-side Overnight Dark comparison of `2×2` at One UI ref `168×162` (**5 × `28.5dp`**, L3 baseline), Fold-tall **`168×260`** (**5 × `48.0dp`**, L3 + `36×15.5` cap + `29×18` sparkline), Fold-tall **`196×300`** (**5 × `56.0dp`**, T1(1.04) `13/10/12/9.5` + `45×17` cap + `29×18` sparkline), and Very tall **`220×360`** (**5 × `68.0dp`**, T1(1.16) `14.5/11/13.5/10.5` + `50×17` cap + `39×21` sparkline). All cards strictly **5 whole rows**, zero footer, crescent moon left of every extended price, `IBKR` empty cell with aligned sparkline, full-precision cents, One UI `R = 28dp` corner-safe. |

---

## 9. Supersessions

- [round8c-widget-footer-icons.md](round8c-widget-footer-icons.md) §3.4 & §5 (`2×2` `visibleRows` uncapped → `6` rows on `168×200`, `40.0dp` `rowHeight` ceiling on `Small`) → **amended by §1 here** (`2×2` capped at `<= 5` whole rows everywhere, uncapped `rowHeight` on `Small`, `168×200` now `5 × 36.0dp`; all cells with `rowHeight <= 35.0dp` remain 100% unchanged).
- [round8c-widget-footer-icons.md](round8c-widget-footer-icons.md) §3.2 & §4.1 (`2×2` font & sparkline tables for tall cells) → **extended by §2–§3 here** with height-driven `tallness` scaling (`t ∈ [0, 1]` over `35..56dp`).
- `StockWidget.kt` `updateAll()` `(MIN_WIDTH, MIN_HEIGHT)` fallback → **superseded by §4 here** (normalized portrait/landscape `MIN/MAX`, API 31+ tall safety anchors, API < 31 `RemoteViews(landscape, portrait)`, `$dpi` in `TickerService` URI).
