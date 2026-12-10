# Round 8b (v0.1.9) — Widget Rows: Sparkline Always, Right-Aligned Session Column

Follow-up to [round8-v019.md](round8-v019.md) §1 and [widgets.md](widgets.md) §3.6, audited against `8144017` (v0.1.9, versionCode 10). The release stays **0.1.9**.

Source references are to `src/android/app/src/main/java/info/zhuoyin/marketviewer/StockWidget.kt` and `src/android/app/src/main/res/layout/widget_row.xml` at `8144017`.

## Implementation amendment

The approved cover layout keeps the full session price at every level. The L6 compact-price proposal and its mockups below record the original design.
The smallest inline style uses 9 / 8 / 9.5 / 7.5 for symbol, session price, regular price and change. Its three gaps are 2 dp each.
The sparkline can narrow to 16 dp. The renderer gives it any spare width after it fits the text.
If a narrow window cannot fit the inline price and a readable symbol, the price sits below the sparkline.
Every row without a current print reserves an empty cell, including during pre-market and post-market handoffs.
The renderer measures the formatted strings in device pixels once per dataset. The widest session quote and regular price block set the columns.
The emulator measurements and captures are in the [widget manifest](../screenshots/v0.1.9-widgets/MANIFEST.md).

## 0. Decision Summary

| # | Request (Zhuo) | Decision |
|---|---|---|
| 1 | The sparkline is never dropped, on any size, including the 2×2 `168dp` reference and the Fold cover | No ladder level hides the sparkline. When a row is too wide, the ladder drops content first (session `%`, then glyph), then steps fonts and gaps down. The sparkline gets narrower only at the last two 2×2 levels, and never below a floor: **2×2 `20×14dp`**, **2×4/4×4 `40dp`**. The old L2/L3 ("sparkline hidden") and L4 ("stacked, sparkline hidden") levels are deleted. |
| 1a | Fold cover 2×2 (`132dp` / `152dp`) | Both stay on **one line** with the sparkline. `152dp` → **L5**: full-precision session price at `9sp`, sparkline `24×15`. `132dp` → **L6**: the session price is shown in a compact form (`668`, not `668.42`) at `9.5sp`, sparkline `20×14`. §4 shows that `132dp` cannot fit a full-precision session price on one line at any font `≥ 8.5sp`. **L6 needs Zhuo's sign-off** (§4.3). |
| 2 | Right-align the session quote | The session quote is a **fixed-width, end-aligned column** directly before the sparkline. Its width is the same on every row of the widget and is decided once per widget from the worst-case content at the chosen level. Rows without an extended print keep the column, but empty, so the sparkline and price block never move. The symbol takes the remaining width on the left. |
| 2a | 4×4 company name | It stays on line 2 under the symbol and can extend under the empty part of the session column. **No conflict**: the session column is on line 1 only. |

Mockups: §8.

---

## 1. Row Anatomy (all sizes)

```
            ┌────────── symbol slot (weight 1) ──────────┐┌g1┐┌── session col (fixed, end) ──┐┌g2┐┌spark┐┌g3┐┌ price col ┐
2×2 / 2×4:  │SYMBOL                                      │    │                  ☾ 668.42 −0.14%│    │ ~~~ │    │    669.37 │
            │                                            │    │                                 │    │     │    │  [−1.49%] │
4×4:        │SYMBOL                                      │    │                  ☾ 668.42 −0.14%│    │ ~~~ │    │    669.37 │
            │Company name (line 2, spans symbol slot + g1 + session col)  │    │     │    │  [−1.49%] │
```

Order is unchanged: **symbol · session quote · sparkline · regular price block**.

Every element to the right of the symbol has a **fixed width for the whole widget**. The sparkline therefore starts at the same `x` on every row, whether or not the row has a print and however wide its symbol or price is.

### 1.1 `widget_row.xml` changes

| View | v0.1.9 (`8144017`) | Round 8b |
|---|---|---|
| `line1` (unnamed `LinearLayout`) | `match_parent`, `gravity center_vertical` | Same, plus `android:baselineAligned="true"` (symbol and session text share a baseline). |
| `R.id.symbol` | `wrap_content`, `maxWidth` 56/64 dp via `setMaxWidth` | `layout_width="0dp"`, `layout_weight="1"`, `gravity="start"`, `maxLines 1`, `ellipsize end`. `setMaxWidth` is removed. |
| `R.id.session_quote` | `wrap_content`, `layout_marginStart 4dp`, `ellipsize end`, `GONE` when there is no print | `wrap_content` in XML. At runtime: `setWidth(px(g1 + sessionCol))`, `setViewPadding(start = px(g1))`, `android:gravity="end"`, `ellipsize none`. **Always `VISIBLE`** while the widget has a session column; rows without a print get `""`. It is `GONE` only when the whole widget has no session column (§3.3). The static `layout_marginStart` is removed, because the gap is now padding inside the fixed width (`setViewLayoutMargin` is API 31+). |
| `R.id.company` | 4×4 company, 2×2 L4 stacked slot | **4×4 company only.** It is never bound on 2×2/2×4. |
| `R.id.identity` | `paddingEnd 4dp` when the chart is shown | `paddingEnd = g2`, always (the chart is always shown). |
| `R.id.chart` | `GONE` at L2+ and W1 | **Always `VISIBLE`.** Bitmap `sparkW × sparkH` from the level table. |
| `R.id.numbers` | `wrap_content`, `paddingStart 4dp` | `paddingStart = g3`. Its width is pinned through its children: `R.id.price.setWidth(px(priceCol))` with `gravity end`, and `R.id.change.setWidth(px(cap))`. This makes the price block the same width on every row. |

All of these calls work through `RemoteViews` on every supported API level (`TextView.setWidth`, `setViewPadding`, and `setTextViewTextSize` are remotable).

### 1.2 Session column content
- Spans are unchanged from §3.6.1: the glyph in `session.tint(p)`, the price in `p.secondary`, and the `%` in `p.market(percent, invert).text`.
- From **L2** on there is no glyph, so the price itself takes `session.tint(p)`. The caption bar still names the session (`☾ Overnight` / `☾ Night`).
- The text is **end-aligned** (`gravity end`), so the last character of every row (the `%` at L0, the last price digit at L1+) lines up on one right edge. Digits are `tnum`, so prices with the same digit count also line up digit by digit.

---

## 2. Width-Fit Ladder (replaces round8-v019.md §1.3 and widgets.md §3.6.3)

Choose **one level for the whole widget**: the lowest level at which every row fits with no ellipsis on any number (§3.4). All rows use that level.

Levels may drop **only the session `%` (L1) and the glyph (L2)**. After L2, only fonts, gaps and (last resort) sparkline width change. **No level hides the sparkline, and no level stacks the session quote.**

### 2.1 2×2 (`WidgetSize.Small`)

| Level | Session column content | Symbol | Session | Price (`LH`) | `%` capsule | Sparkline | Gaps `g1/g2/g3` |
|---|---|---|---|---|---|---|---|
| **L0** | `☾ 668.42 +0.14%` | `14` Bold | `10.5` | `13` (`15`) | `48×15.5`, `10sp`, pad 4 | `28×16` | `4 / 6 / 6` |
| **L1** | `☾ 668.42` | `14` | `10.5` | `13` (`15`) | `48×15.5`, `10sp` | `28×16` | `4 / 6 / 6` |
| **L2** | `668.42` (tinted) | `14` | `10.5` | `13` (`15`) | `48×15.5`, `10sp` | `28×16` | `4 / 6 / 6` |
| **L3** | `668.42` (tinted) | `13` | `10` | `12.5` (`15`) | `44×15`, `9.5sp`, pad 4 | `28×16` | `3 / 4 / 4` |
| **L4** | `668.42` (tinted) | `12` | `9.5` | `12` (`14.5`) | `40×15`, `9sp`, pad 4 | `28×16` | `2 / 3 / 3` |
| **L5** | `668.42` (tinted) | `11` | `9` | `11` (`13.5`) | `35×14`, `8.5sp`, pad 3 | **`24×15`** (narrowed) | `2 / 2 / 3` |
| **L6** | `668` (tinted, compact price §4.2) | `10.5` | `9.5` | `10.5` (`13`) | `33×14`, `9sp`, pad 2 | **`20×14`** (floor) | `2 / 2 / 3` |

### 2.2 2×4 (`Medium`) and 4×4 (`Large`)

`P` is the base price size (`13.5` on 2×4, `14` on 4×4). `C` is the base capsule width and `col` is the base price-column width: on 2×4, `62` / `64` (`58` / `60` below `290dp`); on 4×4, `64` / `68` (`60` / `62` below `290dp`). `S` is the base sparkline: on 2×4, `56×20` (`48×18` below `330dp`); on 4×4, `58×21` (`50×19` below `330dp`).

| Level | Session column content | Symbol | Session | Price | Capsule / col | Sparkline | Gaps |
|---|---|---|---|---|---|---|---|
| **L0** | `☾ 668.42 +0.14%` | `15` Bold | `11.5` | `P` | `C` / `col` | `S` | `6 / 8 / 8` |
| **L1** | `☾ 668.42` | `15` | `11.5` | `P` | `C` / `col` | `S` | `6 / 8 / 8` |
| **L2** | `668.42` (tinted) | `15` | `11.5` | `P` | `C` / `col` | `S` | `6 / 8 / 8` |
| **L3** | `668.42` (tinted) | `14` | `11` | `P − 0.5` | `C − 4` / `col − 4` | `S` | `6 / 6 / 6` |
| **L4** | `668.42` (tinted) | `13` | `10.5` | `P − 1` | `C − 8` / `col − 8` | `44×17` (narrowed) | `4 / 6 / 6` |
| **L5** | `668.42` (tinted) | `13` | `10` | `P − 1` | `C − 10` / `col − 10` | **`40×16`** (floor) | `4 / 4 / 4` |

L3–L5 are not reached on any device in §5 with the default watchlist. They exist for unusually wide watchlists, such as 4-digit prices or `|%| ≥ 10`.

### 2.3 Sizes that do not change
Row heights, the §3.5.4 whole-row formula, visible-row counts, the peek rule, the scroll pill, the caption bar, the header, and the footer are all unchanged. Every 2×2 level has a right column of at most `31.5dp` (L4 `14.5 + 1 + 15 = 30.5`, L5 `28.5`, L6 `28`), so the `32dp` row minimum still holds. The 4×4 left column (`18 + 1 + 12.5 = 31.5dp`) is unchanged at L0–L2.

---

## 3. Column Widths

All widths are in dp, rounded **up** to a whole dp. They are measured with `TextPaint` at the level's typeface and size.

### 3.1 Session column (`sessionCol`)
`sessionCol = ceil(max(template(level), awaiting(level)))`
- `template(level)` is the row text built from the **widest content the watchlist can show at this level**. Digits are `tnum`, so every digit has the same width, and the template only needs the digit counts: `glyph + " " + 8…8.88 + " " + "+8.88%"`. Use the largest integer-digit count among the rows' session prices, and the largest integer-digit count among their session `%`. `+` is used as the sign because it is the widest sign. At L2+ the glyph is omitted. At L6 the compact form from §4.2 is used.
- `awaiting(level)`: on 2×4/4×4 only, the H3 waiting text is `☀ Awaiting` / `☀ 等待报价` (L0) or `☀ —` (L1+). On 2×2 it is `0` (2×2 shows nothing while waiting, unchanged).
- The glyph is `0.8em`, followed by `2dp`. The gap between price and `%` is a `3dp` space.

Values for the default watchlist (3-digit prices, `|%| < 10`):

| | L0 | L1 | L2 | L3 | L4 | L5 | L6 |
|---|---|---|---|---|---|---|---|
| 2×2 | `81` | `44` | `33` | `32` | `30` | `29` | `17` |
| 2×4 / 4×4 | `88` | `48` | `36` | `35` | `33` | `32` | — |

### 3.2 Price column (`priceCol`) and capsule (`cap`)
- `cap = max(levelCap, ceil(measure(worst %) + 2·pad))`. The worst `%` uses the same digit-count template, for example `+8.88%`.
- `priceCol = max(levelCol, cap, ceil(measure(worst price)))`. On 2×2, `levelCol` is the capsule width from §2.1. The worst price is the template for the largest integer-digit count among the rows' regular prices.
- `R.id.price` is `setWidth(priceCol)` with `gravity end`. `R.id.change` is `setWidth(cap)`. Every row's price block is therefore exactly `priceCol` wide.

### 3.3 Rows without an extended print, and widgets without any
- **Some rows have a print** (overnight, pre or post): every row reserves `g1 + sessionCol`. A row without a print (IBKR in the mockups, `SPCX` unavailable, a ticker without a print) gets empty text in the same fixed-width view. Its sparkline and price block sit at exactly the same `x` as the rows above and below it.
- **No row has session content** (regular hours, paused, closed, or every quote without a print): `sessionCol = 0`, `g1 = 0`, and `R.id.session_quote` is `GONE` on every row. The ladder runs again without the column. Fonts can then go back up (for example, the 2×2 ref is L0 with `14sp` symbols during regular hours). The level is still widget-wide, so all rows stay aligned.

### 3.4 Fit test
`symbolSlot = innerWidth − (g1 + sessionCol) − g2 − sparkW − g3 − priceCol`, where `innerWidth = width − 2·hInset`.

A level fits when `need ≤ symbolSlot`, with `need = max over rows of min(measure(symbol), 3.0em × symbolSp)`.

The `3.0em` cap is about one wide 4-letter symbol (`AMZN` ≈ `2.88em` Bold). It keeps one long symbol (`BRK-B`, `BTC-USD`) from pushing the whole widget down to small type. A symbol wider than `symbolSlot` first gets `ScaleXSpan(max(0.85, slot / width))` and then ellipsizes at the end. **Numbers never ellipsize**: the session column and the price column are sized to their content.

If even L6 (2×2) or L5 (2×4/4×4) fails, the widget uses that last level and only the symbol condenses or ellipsizes, as above.

---

## 4. Fold Cover 2×2 — Why `132dp` Needs a Compromise

### 4.1 The arithmetic (`R = 28`, `hInset 12`, inner `108dp`; widest default symbol `AMZN`)
Roboto widths: tnum digit `0.568em`, `.` `0.279em`, Bold caps ≈ Medium × 1.03.

| Same-line attempt | Symbol | Session (full `668.42`) | Spark | Price col | Gaps | Total | vs `108` |
|---|---|---|---|---|---|---|---|
| L5 type (`11 / 9 / 11`) | `31.7` | `29` | `24` | `35` | `7` | `126.7` | **−18.7** |
| All `≈ 9sp` (`10 / 8.5 / 10.5`), spark `20` | `28.8` | `27` | `20` | `34` | `7` | `116.8` | **−8.8** |
| Floor that fits: symbol `9`, session `8`, price `9.5`, capsule `7.5sp`, spark `16` | `25.9` | `25` | `16` | `31` | `6` | `103.9` | fits |

**Minimum sizes for a same-line, full-precision row at `132dp`:** symbol `9sp` Bold, session `8sp`, price `9.5sp`, capsule `7.5sp`, sparkline `16dp`. That is below legibility for a cover screen at arm's length, so it is rejected.

### 4.2 Decision — L6 compact session price (same line, sparkline kept)
At L6 only, the session price uses a compact form, and the regular price keeps full precision:

| Session price | Shown | Example |
|---|---|---|
| `≥ 100` | whole dollars, `%.0f` (`HALF_UP`) | `668.42` → `668` |
| `10 – < 100` | 1 decimal | `48.37` → `48.4` |
| `< 10` | 2 decimals | `7.215` → `7.22` |

This is at most 4 characters for prices under 10 000 (`9.5sp` → `≤ 21.6dp`). At L6 the row is symbol `10.5`, compact session `9.5` (col `17`), sparkline `20×14`, price `10.5`, capsule `33×14 @ 9sp`, gaps `2/2/3`. The total for `AMZN` is `30.3 + 2 + 17 + 2 + 20 + 3 + 33 = 107.3 ≤ 108`.

The `152dp` cover (inner `128dp`) keeps full precision at L5.

### 4.3 Sign-off and the alternative
L6 drops session **cents**. That goes beyond the "drop `%` or glyph only" rule, so it is flagged for Zhuo:
- **Recommended:** accept L6 on the `132dp` cover. Exact session prices stay on the `152dp` cover, the main screen, and Detail.
- **If cents are required:** the only layout with a legible type size is the session price stacked **under the sparkline** in the middle column (not under the symbol). The column would be `30dp` wide, with a `28×12` sparkline on top and the session price at `9.5sp` below, end-aligned. The sparkline stays at `28dp`, the symbol gets `11.5sp`, and the session prices still form one aligned column. Stacking session-under-symbol (the old L4) is not proposed.

---

## 5. Expected Levels and Exact Sizes per Device

Default watchlist (`VOO QQQ IBKR NVDA SPCX AMD AAPL GOOG AMZN META TSLA`, 3-digit prices), Overnight, `R = 28` One UI. `hInset`: 2×2 `13` (`12` below `155dp`); 2×4/4×4 `13` (`12` below `290dp`). `vInset` is unchanged (§3.5.3).

### 5.1 2×2

| Device · size | Inner | Level (extended) | Symbol · session · price | Session col | Spark | Price col / capsule | Gaps | Symbol slot / need | Regular hours |
|---|---|---|---|---|---|---|---|---|---|
| **Pixel / One UI ref** `168×162` | `142` | **L4** | `12` · `9.5` · `12` | `30` | `28×16` | `40` / `40×15 @9` | `2/3/3` | `36 / 34.6` | L0 (`14 · 13`, spark `28`) |
| Fold inner portrait `168×200` | `142` | **L4** | same as ref | `30` | `28×16` | `40` | `2/3/3` | `36 / 34.6` | L0 |
| Fold inner landscape `196×156` | `170` | **L2** | `14` · `10.5` · `13` | `33` | `28×16` | `48` / `48×15.5 @10` | `4/6/6` | `45 / 40.4` | L0 |
| Fold cover 4×5 `152×180` | `128` | **L5** | `11` · `9` · `11` | `29` | **`24×15`** | `35` / `35×14 @8.5` | `2/2/3` | `33 / 31.7` | L3 (`13`, spark `28`) |
| Fold cover 5×6 `132×140` | `108` | **L6** (§4) | `10.5` · `9.5` compact · `10.5` | `17` | **`20×14`** | `33` / `33×14 @9` | `2/2/3` | `31 / 30.3` | L5 (`11`, spark `24`) |

The 2×2 reference loses `2sp` on the symbol (`14 → 12`) to keep a `28dp` sparkline and a full-precision session price. This is the cost of "sparkline at every size". The alternative, keeping `13sp` and narrowing the sparkline to `24dp`, was rejected because the brief allows a narrower sparkline only as a last resort.

### 5.2 2×4 and 4×4

| Device · size | 2×4 level · session col · spark · symbol slot | 4×4 level · session col · spark · symbol slot |
|---|---|---|
| Pixel ref `336×162` / `336×346` | **L0** · `88` · `56×20` · `80` | **L0** · `88` · `58×21` · `74` |
| Fold inner portrait `344×200` / `344×408` | **L0** · `88` · `56×20` · `88` | **L0** · `88` · `58×21` · `82` |
| Fold inner landscape `396×156` / `396×320` | **L0** · `88` · `56×20` · `140` | **L0** · `88` · `58×21` · `134` |
| Fold cover 4×5 `312×180` / `312×368` | **L0** · `88` · `48×18` · `64` | **L0** · `88` · `50×19` · `58` |
| Fold cover 5×6 `268×140` / `268×292` | **L1** · `48` · `48×18` · `66` | **L1** · `48` · `50×19` · `62` |

`need` is `43.2` (`AMZN` at `15sp`) everywhere. Fonts are the §2.2 base fonts.

On 4×4, line 2 (company) spans `symbolSlot + g1 + sessionCol`: `168dp` at ref, `116dp` at `268dp`. It ellipsizes at the end, for example `Interactive Brokers Gro…` on the `268dp` cover. This is unchanged behavior.

Widths come from Roboto Medium `hmtx` metrics. Bold is estimated as Medium × 1.03, because Roboto Bold was not available on the design machine. The runtime `TextPaint` measurement decides the level. The ref 2×2 has a `1.4dp` margin at L4. On a device whose Bold is wider, it may fall to **L5** (spark `24`), and the sparkline is still shown.

---

## 6. Corner Safety
- `hInset` / `vInset` still come from `system_app_widget_background_radius` (§3.5.3) and are unchanged. The v0.1.6 proof (`(13, 8)` is `25.0dp` from the `R = 28` arc center, a `3dp` clearance) still holds.
- Every new element sits between the two inset edges. The symbol is still at `hInset` on the left and the price block still ends at `hInset` on the right. The session column and sparkline are interior.
- Smaller levels only increase corner clearance. The first-row symbol cap height shrinks (`12sp` → ink top `≥ 16dp` from the card edge at the ref). The last row's capsule is narrower (`40` vs `48`) and keeps the same right and bottom insets.

---

## 7. Implementation Notes (`StockWidget.kt`)
- `Cell.chartWidth`: Small returns `28` at every tier (the `tier == 0 -> 0` branch is removed). The level table supplies the final `sparkW × sparkH`.
- Replace `fitLevel(): Int` with `fit(): WidgetFit(level, symbolSp, sessionSp, priceSp, priceLh, capSp, cap, capH, sparkW, sparkH, g1, g2, g3, sessionCol, priceCol)`. Delete `if (width < 155) return 4`. Loop over L0..L6 (Small) or L0..L5 (Medium/Large) using §3.4.
- Compute the fit **once per data set**: in `TickerService.onDataSetChanged()` (cache it with `state`) and once in `frame()` for the caption. Today `row()` recomputes it for every row.
- `sessionLine(..., level)`: L1+ drops `%`; L2+ returns `tag = ""`; L6 uses `formatCompactSessionPrice()` (§4.2). The waiting line is unchanged.
- `row()`: remove the `level == 4` `ScaleXSpan` branch and the `symbolBudget` / `setMaxWidth` logic. Apply the §3.4 `ScaleXSpan(≥ 0.85)` only when `measure(symbol) > symbolSlot`. Always bind the chart. Use `setWidth` / `setViewPadding` as in §1.1.
- `R.id.company` is bound only when `cell.header`.

---

## 8. Mockups (`docs/design/mockups/`, `@2x` PNG in `png/`, each `< 300 KB`)

| Mockup | Shows |
|---|---|
| [widget-2x2-sparkline-sessioncol-overnight-dark](mockups/widget-2x2-sparkline-sessioncol-overnight-dark.html) · [light](mockups/widget-2x2-sparkline-sessioncol-overnight-light.html) | 2×2 ref `168×162` (L4), Fold inner portrait `168×200` (L4), inner landscape `196×156` (L2). Sparkline on every row; IBKR has no print, and its column is empty with no shift. |
| [widget-2x2-cover-sparkline-overnight-dark](mockups/widget-2x2-cover-sparkline-overnight-dark.html) | Fold cover `132×140` (L6 compact session price, spark `20×14`) and `152×180` (L5, spark `24×15`) |
| [widget-2x4-sessioncol-overnight-dark](mockups/widget-2x4-sessioncol-overnight-dark.html) · [light](mockups/widget-2x4-sessioncol-overnight-light.html) | 2×4 `336×162` (L0, col `88`) and `268×140` (L1, col `48`) |
| [widget-4x4-sessioncol-overnight-dark](mockups/widget-4x4-sessioncol-overnight-dark.html) | 4×4 `336×346` (L0) and `268×292` (L1). The company is on line 2. |

Pre-market and post-market variants were not produced. They differ only in glyph and tint (`☀` / `◐`, `session.tint`); the column geometry is identical.

---

## 9. Tests (updated expectations)

### 9.1 `WidgetSessionLineTest` (JVM)
For quote `101.25`, `+1.25%`, the expected text per level is:
`L0 "☾ 101.25 +1.25%"`, `L1 "☾ 101.25"`, `L2–L5 "101.25"`, `L6 "101"`. Add L6 cases `48.37 → "48.4"` and `7.215 → "7.22"`.

The waiting line (H3) is unchanged: L0 `Awaiting` / `等待报价`, L1+ `—`, and 2×2 `null`.

### 9.2 `WidgetFitLadderTest` (JVM, Robolectric `TextPaint`; replaces round8-v019.md §1.6 expectations)

| Size · `w×h` | Overnight level | Spark | Regular-hours level |
|---|---|---|---|
| 2×2 `168×162`, `168×200` | **L4** (L5 also accepted, §5) | `28×16` (`24` if L5) | L0 |
| 2×2 `196×156` | **L2** | `28×16` | L0 |
| 2×2 `152×180` | **L5** | `24×15` | L3 |
| 2×2 `132×140` | **L6** | `20×14` | L5 |
| 2×4 `336×162`, `344×200`, `396×156`, `312×180` | **L0** | `56` / `48` | L0 |
| 2×4 `268×140` | **L1** | `48×18` | L0 |
| 4×4 `336×346`, `344×408`, `396×320`, `312×368` | **L0** | `58` / `50` | L0 |
| 4×4 `268×292` | **L1** | `50×19` | L0 |

Each case also asserts:
- `R.id.chart` is `VISIBLE` on every row at every level, and `sparkW ≥ floor` (2×2 `20`, others `40`). No level returns a hidden chart. Delete the old "L2+ chart GONE" and "W1 → L4" assertions.
- `measure(sessionText) ≤ sessionCol` and `measure(price) ≤ priceCol` (no number ellipsis). For every ≤ 4-char symbol, `measure(symbol) ≤ symbolSlot`.
- The session view width (`g1 + sessionCol`) is identical on every row. A row without a print has text `""` and the **same width**.
- With every row in `REGULAR`, `R.id.session_quote` is `GONE` on all rows and the level is recomputed without the column.

### 9.3 Layout / instrumented (`HostedWidgetTest`, `WidgetPreviewTest`)
- For every hosted size above, the left edge of `R.id.chart` is equal (± 1 px) on all rows, including rows without a print. The right edge of `R.id.session_quote` is also equal on all rows.
- 4×4: `R.id.company` is `VISIBLE` in every session. 2×2/2×4: `R.id.company` is never bound.
- `WholeRowTest` is unchanged: every integer height `130..220dp` × {overnight, regular} gives the v0.1.8 row counts.
- Screenshot tests: the six round 8b mockup states in §8. They replace the `widget-*-sidebyside-overnight-*` set.

---

## 10. Supersessions
- round8-v019.md §1.1 "session quote right after the symbol" → §1 here (fixed, end-aligned column before the sparkline).
- round8-v019.md §1.3 / widgets.md §3.6.3 ladder L0–L4 → §2 here. **L2 "sparkline hidden", L3 "hidden + no glyph", and L4 "stacked, hidden" are deleted.**
- round8-v019.md §1.4 expected levels → §5 here.
- round8-v019.md §1.6 → §9 here.
- widgets.md §3.6.2 sparkline row "hidden at L2+ and W1" → never hidden. The 2×2 "Company (line 2) L4 slot" → never.
