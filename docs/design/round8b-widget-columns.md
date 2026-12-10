# Round 8b (v0.1.9) — Widget Rows: Sparkline Always, Right-Aligned Session Column

Follow-up to [round8-v019.md](round8-v019.md) §1 and [widgets.md](widgets.md) §3.6, audited against `8144017` (v0.1.9, versionCode 10). The release stays **0.1.9**.

Source references are to `src/android/app/src/main/java/info/zhuoyin/marketviewer/StockWidget.kt` and `src/android/app/src/main/res/layout/widget_row.xml` at `8144017`.

## Review & Implementation Amendment

> **Round 8c Revision ([round8c-widget-footer-icons.md](round8c-widget-footer-icons.md)):** Builds on Round 8b (sparkline always shown, right-aligned session column, full-precision prices) with three updates for v0.1.9: (1) removes the footer (`caption_bar` and non-empty `widget_footer.xml`) on `2×2` and `2×4` only (`4×4` header and footer unchanged) to gain +1 whole ticker row; (2) keeps a session icon (`session_overnight`, `session_pre_market`, refined `◐` `session_after_hours`) to the left of the extended price at **every** ladder level including `2×2` Fold cover; and (3) steps row typography slightly smaller overall (`28dp` / `33dp` whole-row floors, zero half rows). See [round8c-widget-footer-icons.md](round8c-widget-footer-icons.md) for current ladder tables, per-window font sizes, and whole-row counts.

- **No cents dropped at any size or level.** The earlier draft proposed an L6 whole-dollar compact session price (`668.42 → 668`) for the `132dp` Fold cover; that proposal is **rejected and removed**.
- **Approved `132dp` cover layout (L6 full-precision inline):** `9 / 8 / 9.5 / 7.5` (`symbol / session / price / % capsule`), gaps `2 / 2 / 2`, sparkline inline floor `16×14dp`, with any remaining horizontal spare width returned to the sparkline up to `28×14dp` (yielding `~18–20×14dp` on the default 3-digit watchlist). Verified crisp and unclipped on Pixel 6 API 35 emulator renders ([widget manifest](../screenshots/v0.1.9-widgets/MANIFEST.md)).
- **Overflow fallback (L6-stacked, session-under-sparkline):** only if even L6 inline cannot fit a readable symbol (`symbolSlot < 0.85 × need`, e.g., 4-digit prices on `132dp` or a widget resized `< 126dp`), the full-precision session price (`9.5sp`, tinted, end-aligned) moves directly beneath a `28×12dp` sparkline inside a fixed-width middle column.
- **Exact measurement & waiting rows:** the renderer measures actual formatted `displayText` strings in device pixels once per dataset (with `☀\uFE0E` text-presentation selector for pre-market). Every row without a current print reserves an empty cell, including during pre-market and post-market waiting handoffs.

## 0. Decision Summary

| # | Request (Zhuo) | Decision |
|---|---|---|
| 1 | The sparkline is never dropped, on any size, including the 2×2 `168dp` reference and the Fold cover | No ladder level hides the sparkline. When a row is too wide, the ladder drops content first (session `%`, then glyph), then steps fonts and gaps down. The sparkline gets narrower only at the last two 2×2 levels, and any spare width at the chosen level is returned to the sparkline up to its base width. Inline floors: **2×2 `16×14dp`** (expands to `~18–20×14dp` on `132dp` cover), **2×4/4×4 `40dp`**. The old L2/L3 ("sparkline hidden") and L4 ("stacked under symbol, sparkline hidden") levels are deleted. |
| 1a | Fold cover 2×2 (`132dp` / `152dp`) | Both keep **full-precision session prices** (never drop cents) on **one line** with the sparkline. `152dp` → **L5**: full-precision session price at `9sp`, sparkline `24×15` (plus spare width). `132dp` → **L6**: full-precision session price (`668.42`) at `8sp` with `9sp` symbol, `9.5sp` price, `7.5sp` capsule, gaps `2/2/2`, sparkline `16×14` floor (expanding with spare width to `~18–20×14`). If an even narrower window or 4-digit prices cannot fit L6 inline without squeezing the symbol past `0.85×`, **L6-stacked** puts the full-precision session price directly **under the sparkline** (`28×12`), never dropping cents (§4). |
| 2 | Right-align the session quote | The session quote is a **fixed-width, end-aligned column** directly before the sparkline. Its width is the same on every row of the widget and is decided once per widget from the widest formatted session quote at the chosen level. Rows without an extended print keep the column, but empty, so the sparkline and price block never move. The symbol takes the remaining width on the left. |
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
| `R.id.chart` | `GONE` at L2+ and W1 | **Always `VISIBLE`.** Wrapped in a vertical middle `LinearLayout` (`gravity="end"`) with `R.id.stacked_quote`. Bitmap `sparkW × sparkH` from the level table (with spare-width expansion, §3.4). |
| `R.id.stacked_quote` | *(new)* | `GONE` at all inline levels (L0–L6). Used **only** for the L6-stacked overflow fallback (§4.3), showing the full-precision session price end-aligned directly beneath `R.id.chart` in a fixed-width middle column. |
| `R.id.numbers` | `wrap_content`, `paddingStart 4dp` | `paddingStart = g3`. Its width is pinned through its children: `R.id.price.setWidth(px(priceCol))` with `gravity end`, and `R.id.change.setWidth(px(cap))`. This makes the price block the same width on every row. |

All of these calls work through `RemoteViews` on every supported API level (`TextView.setWidth`, `setViewPadding`, and `setTextViewTextSize` are remotable).

### 1.2 Session column content
- Spans are unchanged from §3.6.1: the glyph in `session.tint(p)`, the price in `p.secondary`, and the `%` in `p.market(percent, invert).text`.
- From **L2** on there is no glyph, so the price itself takes `session.tint(p)`. The caption bar still names the session (`☾ Overnight` / `☾ Night`).
- The text is **end-aligned** (`gravity end`), so the last character of every row (the `%` at L0, the last price digit at L1+) lines up on one right edge. Digits are `tnum`, so prices with the same digit count also line up digit by digit.

---

## 2. Width-Fit Ladder (replaces round8-v019.md §1.3 and widgets.md §3.6.3)

Choose **one level for the whole widget**: the lowest level at which every row fits with no ellipsis on any number (§3.4). All rows use that level.

Levels may drop **only the session `%` (L1) and the glyph (L2)**. After L2, only fonts, gaps and (last resort) sparkline width change. **Cents are never dropped, no level hides the sparkline, and no level stacks the session quote under the symbol.** (Only the L6-stacked overflow fallback in §4.3 places the full-precision session price under the sparkline when even L6 inline cannot fit a readable symbol.)

### 2.1 2×2 (`WidgetSize.Small`)

| Level | Session column content | Symbol | Session | Price (`LH`) | `%` capsule | Sparkline | Gaps `g1/g2/g3` |
|---|---|---|---|---|---|---|---|
| **L0** | `☾ 668.42 +0.14%` | `14` Bold | `10.5` | `13` (`15`) | `48×15.5`, `10sp`, pad 4 | `28×16` | `4 / 6 / 6` |
| **L1** | `☾ 668.42` | `14` | `10.5` | `13` (`15`) | `48×15.5`, `10sp` | `28×16` | `4 / 6 / 6` |
| **L2** | `668.42` (tinted) | `14` | `10.5` | `13` (`15`) | `48×15.5`, `10sp` | `28×16` | `4 / 6 / 6` |
| **L3** | `668.42` (tinted) | `13` | `10` | `12.5` (`15`) | `44×15`, `9.5sp`, pad 4 | `28×16` | `3 / 4 / 4` |
| **L4** | `668.42` (tinted) | `12` | `9.5` | `12` (`14.5`) | `40×15`, `9sp`, pad 4 | `28×16` | `2 / 3 / 3` |
| **L5** | `668.42` (tinted) | `11` | `9` | `11` (`13.5`) | `35×14`, `8.5sp`, pad 3 | **`24×15`** (expands up to `28×15`) | `2 / 2 / 3` |
| **L6** | `668.42` (tinted, full precision §4.2) | `9` | `8` | `9.5` (`12.5`) | `31×14`, `7.5sp`, pad 2 | **`16×14`** floor (expands up to `28×14`) | `2 / 2 / 2` |

*L6-stacked overflow fallback (§4.3):* if at L6 (`width < 240dp`, session active) `symbolSlot < 0.85 × need` (e.g., 4-digit prices on `132dp` or `< 126dp`), keep full precision by placing the session price (`9.5sp` tinted, end-aligned) under a `28×12` sparkline (`symbol 11.5sp`, falling back to `9sp` if still tight).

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
Row heights, the §3.5.4 whole-row formula, visible-row counts, the peek rule, the scroll pill, the caption bar, the header, and the footer are all unchanged. Every 2×2 level has a right column of at most `31.5dp` (L4 `14.5 + 1 + 15 = 30.5`, L5 `28.5`, L6 `12.5 + 1 + 14 = 27.5`), and the L6-stacked middle column is `12 + 1 + 11 = 24dp`, so the `32dp` row minimum still holds. The 4×4 left column (`18 + 1 + 12.5 = 31.5dp`) is unchanged at L0–L2.

---

## 3. Column Widths

All widths are in dp, rounded **up** to a whole dp. They are measured with `TextPaint` at the level's typeface and size.

### 3.1 Session column (`sessionCol`)
`sessionCol = ceil(max over rows of measure(displayText))`
- Measure the **actual formatted `displayText` strings** across the watchlist once per dataset in device pixels using `TextPaint` at the level's typeface (`sans-serif-medium`) and size (`tnum`). Using actual formatted strings avoids over-allocating unused dp on tight 2×2 screens while keeping every row's column width identical.
- Pre-market sun glyphs use `☀\uFE0E` (text presentation selector) so Android does not substitute a wider color emoji.
- Rows without an active print (including pre-market and post-market waiting handoffs) return `null` from `sessionLine()` and render `""` inside the same fixed-width column so the sparkline never shifts.
- At L6, the session price stays **full precision** (e.g., `668.42`, never compacted to whole dollars).

Typical values for the default watchlist (3-digit prices, `|%| < 10`):

| | L0 | L1 | L2 | L3 | L4 | L5 | L6 |
|---|---|---|---|---|---|---|---|
| 2×2 | `81` | `44` | `33` | `32` | `30` | `29` | `25` |
| 2×4 / 4×4 | `88` | `48` | `36` | `35` | `33` | `32` | — |

### 3.2 Price column (`priceCol`) and capsule (`cap`)
- `cap = max(levelCap, ceil(measure(worst %) + 2·pad))`. The worst `%` uses the same digit-count template, for example `+8.88%`.
- `priceCol = max(levelCol, cap, ceil(measure(worst price)))`. On 2×2, `levelCol` is the capsule width from §2.1. The worst price is the template for the largest integer-digit count among the rows' regular prices.
- `R.id.price` is `setWidth(priceCol)` with `gravity end`. `R.id.change` is `setWidth(cap)`. Every row's price block is therefore exactly `priceCol` wide.

### 3.3 Rows without an extended print, and widgets without any
- **Some rows have a print** (overnight, pre or post): every row reserves `g1 + sessionCol`. A row without a print (IBKR in the mockups, `SPCX` unavailable, a ticker without a print) gets empty text in the same fixed-width view. Its sparkline and price block sit at exactly the same `x` as the rows above and below it.
- **No row has session content** (regular hours, paused, closed, or every quote without a print): `sessionCol = 0`, `g1 = 0`, and `R.id.session_quote` is `GONE` on every row. The ladder runs again without the column. Fonts can then go back up (for example, the 2×2 ref is L0 with `14sp` symbols during regular hours). The level is still widget-wide, so all rows stay aligned.

### 3.4 Fit test, spare-width sparkline expansion, and overflow fallback
`symbolSlot = innerWidth − (g1 + sessionCol) − g2 − sparkW − g3 − priceCol`, where `innerWidth = width − 2·hInset`.

A level fits when `need ≤ symbolSlot`, with `need = max over rows of min(measure(symbol), 3.0em × symbolSp)`.

The `3.0em` cap is about one wide 4-letter symbol (`AMZN` ≈ `2.88em` Bold). It keeps one long symbol (`BRK-B`, `BTC-USD`) from pushing the whole widget down to small type. A symbol wider than `symbolSlot` first gets `ScaleXSpan(max(0.85, slot / width))` and then ellipsizes at the end. **Numbers never ellipsize**: the session column and the price column are sized to their content.

- **Spare-width sparkline expansion:** once a level passes `need ≤ symbolSlot`, if `sparkW < baseSparkW` (e.g., 2×2 L5 `24dp` or L6 `16dp`), give `min(baseSparkW − sparkW, floor(symbolSlot − need))` back to `sparkW` and recompute `symbolSlot`. This ensures the sparkline narrows only by the exact amount needed.
- **Narrow-resized 2×4/4×4 (`width < 240dp`):** if a launcher resizes a Medium/Large widget below `240dp`, append 2×2 L3–L6 to the candidate list so the sparkline is never hidden and numbers never clip.
- **L6-stacked overflow fallback:** if the last level still fails on a narrow widget (`width < 240dp`, `sessionCol > 0`, `symbolSlot < 0.85 × need`), switch to the **session-under-sparkline** fallback (§4.3) rather than dropping cents or hiding the sparkline. Otherwise (e.g., wide widget), use the last level and condense/ellipsize only the symbol.

---

## 4. Fold Cover 2×2 — `132dp` Full-Precision Decision

### 4.1 The arithmetic (`R = 28`, `hInset 12`, inner `108dp`; widest default symbol `AMZN`)
Roboto widths: tnum digit `0.568em`, `.` `0.279em`, Bold caps ≈ Medium × 1.03.

| Same-line attempt | Symbol | Session (full `668.42`) | Spark | Price col | Gaps | Total | vs `108` |
|---|---|---|---|---|---|---|---|
| L5 type (`11 / 9 / 11`) | `31.7` | `29` | `24` | `35` | `7` | `126.7` | **−18.7** |
| All `≈ 9sp` (`10 / 8.5 / 10.5`), spark `20` | `28.8` | `27` | `20` | `34` | `7` | `116.8` | **−8.8** |
| **L6 (approved):** symbol `9`, session `8`, price `9.5`, capsule `7.5sp`, spark `16` floor | `25.9` | `25` | `16` (+4 spare → `20`) | `31` | `6` | `103.9` | **fits (+4.1)** |

### 4.2 Decision — L6 full-precision inline (no cents dropped)
**Cents are never dropped from the session price.** An earlier draft proposed compacting L6 session prices (`668.42 → 668`), which is **rejected**.

At **L6**, the `132dp` cover keeps full precision on **one line** with the sparkline:
- Symbol `9sp` Bold, session `8sp` Medium (`tnum`, tinted, full precision `668.42`), regular price `9.5sp` SemiBold (`LH 12.5`), `%` capsule `31×14 @ 7.5sp` (`pad 2`), gaps `2 / 2 / 2`, sparkline `16×14dp` floor.
- Because `103.9dp ≤ 108dp` leaves `+4.1dp` spare even for `AMZN`, spare-width expansion (§3.4) widens the sparkline to **`~18–20×14dp`** on Android.
- **Why full-precision inline beats session-under-sparkline as the primary `132dp` layout:**
  1. Keeps the exact 4-column horizontal order (`symbol · session quote · sparkline · regular price block`) and single right-aligned session column directly before the sparkline on every widget size.
  2. Verified on real Pixel 6 API 35 emulator renders (`after-2x2-cover-overnight-en-dark.png`, `after-2x2-cover-overnight-zh-light.png`): crisp, zero clipping, zero ellipsis, clear trend line, `3` whole rows, corner-safe (`27.5dp ≤ 32dp` right column).
  3. No layout paradigm shift between the `152dp` (`4×5`) and `132dp` (`5×6`) Fold cover grids.

The `152dp` cover (inner `128dp`) stays at L5 (`11 / 9 / 11`, sparkline `24×15` + spare width).

### 4.3 Overflow fallback — L6-stacked (session under sparkline)
When **even L6 full-precision inline cannot fit** a readable symbol (`width < 240dp`, `sessionCol > 0`, `symbolSlot < 0.85 × need` — for example, 4-digit prices such as `1234.56` on `132dp`, or a launcher resizing the widget below `126dp` down to `minWidth 110dp`):
- Move the full-precision session price (`9.5sp` tinted, end-aligned) into `R.id.stacked_quote` directly **under** a `28×12dp` sparkline inside the middle vertical column (`middleCol = max(sessionCol, sparkW)`).
- Symbol recovers to `11.5sp` (falling back to L6 `9sp` if `11.5sp` at `0.85×` still exceeds `symbolSlot`).
- Middle-column height is `12 + 1 + 11 = 24dp ≤ 32dp`, so whole-row counts and corner safety are unchanged.
- Rows without a print keep the fixed `middleCol` width (`stacked_quote` blank/empty at the same width or chart aligned to the same edge) so the sparkline never shifts.
- Stacking session-under-symbol (the old round-8 L4) remains deleted.

---

## 5. Expected Levels and Exact Sizes per Device

Default watchlist (`VOO QQQ IBKR NVDA SPCX AMD AAPL GOOG AMZN META TSLA`, 3-digit prices), Overnight, `R = 28` One UI. `hInset`: 2×2 `13` (`12` below `155dp`); 2×4/4×4 `13` (`12` below `290dp`). `vInset` is unchanged (§3.5.3).

### 5.1 2×2

| Device · size | Inner | Level (extended) | Symbol · session · price | Session col | Spark | Price col / capsule | Gaps | Symbol slot / need | Regular hours |
|---|---|---|---|---|---|---|---|---|---|
| **Pixel / One UI ref** `168×162` | `142` | **L4** | `12` · `9.5` · `12` | `30` | `28×16` | `40` / `40×15 @9` | `2/3/3` | `36 / 34.6` | L0 (`14 · 13`, spark `28`) |
| Fold inner portrait `168×200` | `142` | **L4** | same as ref | `30` | `28×16` | `40` | `2/3/3` | `36 / 34.6` | L0 |
| Fold inner landscape `196×156` | `170` | **L2** | `14` · `10.5` · `13` | `33` | `28×16` | `48` / `48×15.5 @10` | `4/6/6` | `45 / 40.4` | L0 |
| Fold cover 4×5 `152×180` | `128` | **L5** | `11` · `9` · `11` | `29` | **`24×15`** (+spare) | `35` / `35×14 @8.5` | `2/2/3` | `33 / 31.7` | L3 (`13`, spark `28`) |
| Fold cover 5×6 `132×140` | `108` | **L6** (§4) | `9` · `8` (full) · `9.5` | `25` | **`16×14`** floor (expands to `~18–20×14`) | `31` / `31×14 @7.5` | `2/2/2` | `30 / 25.9` (pre-expand) | L5 (`11`, spark expands to `28×15`) |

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

## 7. Implementation Notes (`StockWidget.kt`, `WidgetFit.kt`)
- `Cell.chartWidth`: Small returns `28` at every tier (the `tier == 0 -> 0` branch is removed). The level table supplies the initial `sparkW × sparkH`, and spare-width expansion (§3.4) widens `sparkW` back toward `chartWidth` when room permits.
- Replace `fitLevel(): Int` with `Cell.fit(entries, density): WidgetFit` (in `WidgetFit.kt`). Delete `if (width < 155) return 4`. Loop over L0..L6 (Small) or L0..L5 (Medium/Large, appending Small L3–L6 if resized `< 240dp`) using §3.4. If the last level leaves `symbolSlot < 0.85 × need` on `< 240dp` with an active session, return `stacked = true` (L6-stacked overflow fallback, §4.3).
- Compute the fit **once per dataset**: in `WidgetRowSet` / `TickerService.onDataSetChanged()` and once in `frame()` for the caption.
- `sessionLine(..., level)`: L1+ drops `%`; L2+ returns `tag = ""`; **all levels (including L6) keep full precision (`formatPrice(print.price)`)**. No compact/whole-dollar session formatter.
- `row()`: remove the old `level == 4` stacked-under-symbol branch and the `symbolBudget` / `setMaxWidth` logic. Apply the §3.4 `ScaleXSpan(≥ 0.85)` only when `measure(symbol) > symbolSlot`. Always bind `R.id.chart`. Bind `R.id.stacked_quote` only when `fit.stacked`; otherwise keep it `GONE` and bind `R.id.session_quote` with `setWidth` / `setViewPadding` as in §1.1.
- `R.id.company` is bound only when `cell.header`.

---

## 8. Mockups (`docs/design/mockups/`, `@2x` PNG in `png/`, each `< 300 KB`)

| Mockup | Shows |
|---|---|
| [widget-2x2-sparkline-sessioncol-overnight-dark](mockups/widget-2x2-sparkline-sessioncol-overnight-dark.html) · [light](mockups/widget-2x2-sparkline-sessioncol-overnight-light.html) | 2×2 ref `168×162` (L4), Fold inner portrait `168×200` (L4), inner landscape `196×156` (L2). Sparkline on every row; IBKR has no print, and its column is empty with no shift. |
| [widget-2x2-cover-sparkline-overnight-dark](mockups/widget-2x2-cover-sparkline-overnight-dark.html) | Fold cover `132×140` (L6 full-precision session price `668.42`, spark `20×14` expanded from `16dp` floor) and `152×180` (L5, spark `24×15`) |
| [widget-2x4-sessioncol-overnight-dark](mockups/widget-2x4-sessioncol-overnight-dark.html) · [light](mockups/widget-2x4-sessioncol-overnight-light.html) | 2×4 `336×162` (L0, col `88`) and `268×140` (L1, col `48`) |
| [widget-4x4-sessioncol-overnight-dark](mockups/widget-4x4-sessioncol-overnight-dark.html) | 4×4 `336×346` (L0) and `268×292` (L1). The company is on line 2. |

Pre-market and post-market variants were not produced as HTML mockups (only glyph and tint differ); emulator captures for Pre-Market and Post-Market are recorded in [widget manifest](../screenshots/v0.1.9-widgets/MANIFEST.md).

---

## 9. Tests (updated expectations)

### 9.1 `WidgetSessionLineTest` (JVM)
For quote `101.25`, `+1.25%`, the expected text per level is:
`L0 "☾ 101.25 +1.25%"`, `L1 "☾ 101.25"`, `L2–L6 "101.25"` (**full precision at every level, cents never dropped**).

Missing, inactive, stale, or waiting (no current print) quotes return `null`.

### 9.2 `WidgetFitLadderTest` (JVM / instrumented; replaces round8-v019.md §1.6 expectations)

| Size · `w×h` | Overnight level | Spark | Regular-hours level |
|---|---|---|---|
| 2×2 `168×162`, `168×200` | **L4** (L5 also accepted, §5) | `28×16` (`≥ 24` if L5) | L0 |
| 2×2 `196×156` | **L2** | `28×16` | L0 |
| 2×2 `152×180` | **L5** | `≥ 24×15` | L3 |
| 2×2 `132×140` | **L6** (full precision inline; L6-stacked only on overflow) | `≥ 16×14` (expands to `~18–20×14`) | L5 (spark expands up to `28×15`) |
| 2×4 `336×162`, `344×200`, `396×156`, `312×180` | **L0** | `56` / `48` | L0 |
| 2×4 `268×140` | **L1** | `48×18` | L0 |
| 4×4 `336×346`, `344×408`, `396×320`, `312×368` | **L0** | `58` / `50` | L0 |
| 4×4 `268×292` | **L1** | `50×19` | L0 |

Each case also asserts:
- `R.id.chart` is `VISIBLE` on every row at every level, and `sparkW ≥ floor` (2×2 `16`, others `40`). No level returns a hidden chart. Delete the old "L2+ chart GONE" and "W1 → L4" assertions.
- Session price retains full precision (`formatPrice(print.price)`) at every level including `132×140` cover; `measure(sessionText) ≤ sessionCol` and `measure(price) ≤ priceCol` (no number ellipsis). For every ≤ 4-char symbol, `measure(symbol) ≤ symbolSlot` (or `≥ 0.85×` condensed / L6-stacked fallback on 4-digit overflow).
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
