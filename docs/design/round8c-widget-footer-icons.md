# Round 8c (v0.1.9) — Widget Revision: No 2×2/2×4 Footer, Always-On Session Icons, Compact Typography

Follow-up to [round8b-widget-columns.md](round8b-widget-columns.md) and [widgets.md](widgets.md) §3.6, audited against `b770ead` (v0.1.9, versionCode 10). The release stays **0.1.9** (`versionCode 10`).

Source references are to `src/android/app/src/main/java/info/zhuoyin/marketviewer/StockWidget.kt`, `WidgetFit.kt`, `WidgetRefresh.kt`, `SessionDisplay.kt`, and `src/android/app/src/main/res/{layout/widget.xml, layout/widget_footer.xml, layout/widget_row.xml, drawable/session_*.xml}` at `b770ead`.

---

## 0. Decision Summary

| # | Request | Decision |
|---|---|---|
| 1 | Remove footer on `2×2` and `2×4` only; use freed height for +1 whole row; keep `4×4` header & footer unchanged | Remove **both** the fixed `16.5dp` bottom caption bar (`R.id.caption_bar` + `R.id.caption_rule`) **and** the scrollable bottom list footer item (`widget_footer.xml`, when watchlist is non-empty) on `WidgetSize.Small` (`2×2`) and `WidgetSize.Medium` (`2×4`). `4×4` (`WidgetSize.Large`) keeps its `27.5dp` header and `16.5dp` fixed bottom caption bar unchanged. Together with slightly smaller row typography (§3), `minRowDp` drops to `28.0dp` on `2×2`/`2×4` (`33.0dp` on `4×4`), giving **+1 whole ticker row** on every `2×2` and `2×4` device size (identical row count in Overnight and Regular, zero half rows, full One UI `R = 28dp` corner clearance). |
| 1a | Refresh & click affordances that lived in the removed `2×2`/`2×4` footer | **Explicitly accounted for (§1.2):** tapping any ticker row on `2×2`/`2×4` still opens `MainActivity` (`WidgetTapActivity`), which immediately executes foreground launch refresh (`ON_START`, Round 8 item 4) and pushes fresh quotes to all widgets. Periodic WorkManager (`15/30/60m`), short AlarmManager (`1/5m`), and best-effort screen-on/unlock refresh (`ACTION_SCREEN_ON` + `ACTION_USER_PRESENT` → `needsWakeRefresh()`) continue unchanged. In-widget manual refresh (`↻` button + `caption_bar` tap) stays on `4×4`. Trade-off for `Interval.Manual` documented in §1.2. |
| 2 | Session icon to the LEFT of extended-hours price on every extended row (`2×2`, `2×4`, `4×4`), including `2×2` Fold cover | **No ladder level drops the session icon.** Every extended row renders a crisp vector icon (`R.id.session_icon`, tinted `session.tint(p)`) inside the fixed-width, right-aligned `R.id.session_col` immediately left of the extended price (`color.text.secondary`, full precision with cents): crescent moon (`session_overnight`) for Overnight, rising sun over horizon (`session_pre_market`) for Pre-Market, and twilight half-disc (`◐`, refined `session_after_hours`) for After Hours (§2). Rows without an extended print keep `R.id.session_col` visible and empty at the exact same width so the sparkline never shifts. Regular hours omit the session column widget-wide (`View.GONE`). |
| 3 | Slightly smaller fonts overall on all sizes; keep `2×2` sparkline at every size; keep full-precision prices with cents; keep whole rows | Step base row fonts down by `1–1.5sp` across `2×2`, `2×4`, and `4×4` (and `4×4` company `10.5 → 9.5sp`). The sparkline is still **never hidden** (`2×2` floor `16×13dp` with spare-width expansion, `2×4`/`4×4` floor `40dp`), cents are **never dropped**, and **every widget size snaps strictly to whole rows** (`maxWholeRowDp = 40.0dp`, zero half rows). Complete per-window fonts and whole-row counts in §4–§5. |

Mockups: §8 (`docs/design/mockups/`, `@2x` PNG in `png/`, every file `< 300 KB`).

---

## 1. Footer Removal (`2×2` & `2×4` Only) & Refresh-Affordance Contract

### 1.1 What is removed and what stays

`StockWidget.kt` currently has two footer mechanisms on `2×2` and `2×4`:
1. **Fixed bottom caption bar (`widget.xml`: `R.id.caption_rule` `0.5dp` + `R.id.caption_bar` `16dp` = `16.5dp`)**: rendered whenever `market.showWidgetCaption` is true (`OVERNIGHT`, `PRE_MARKET`, `AFTER_HOURS`, `PAUSED`, `CLOSED_WEEKEND`, `CLOSED_HOLIDAY`, `EARLY_CLOSE`), displaying e.g. `☾ Overnight | Close · Fri Dec 4` (`2×2`), `☾ Mon Dec 7 trading day · Close · Fri Dec 4 | Sun 10:48 PM ↻` (`2×4`), or `☾夜盘 … 收盘 12/4 周五` (`zh-CN`).
2. **Scrollable list footer row (`widget_footer.xml`: `R.id.footer`, `28–30dp`)**: appended at index `tickers.size` by `TickerService.getCount()` (`StockWidget.kt:413`) whenever `!cell.header` (`2×2` and `2×4`), showing `"Sun 10:48 PM ↻"` or `"Updated Sun 10:48 PM · Refresh ↻"`.

**Round 8c rules:**

| Surface | `2×2` (`Small`) | `2×4` (`Medium`) | `4×4` (`Large`) |
|---|---|---|---|
| Top header (`R.id.header`, `27.5dp`) | `GONE` *(unchanged)* | `GONE` *(unchanged)* | **`VISIBLE` — unchanged** (`Stocks Dec 7`, session pill, timestamp, `↻` button) |
| Fixed bottom caption bar (`R.id.caption_bar` + `R.id.caption_rule`, `16.5dp`) | **`GONE` in all sessions** *(removed)* | **`GONE` in all sessions** *(removed)* | **`VISIBLE` when `market.showWidgetCaption` — unchanged** (`Close · Fri Dec 4 \| ☾ Mon Dec 7 trading day`) |
| Scrollable list footer (`widget_footer.xml`, `R.id.footer`) | **Removed when watchlist is non-empty** *(empty-watchlist fallback only)* | **Removed when watchlist is non-empty** *(empty-watchlist fallback only)* | **Already absent when non-empty** *(unchanged)* |

**Why remove `widget_footer.xml` on non-empty `2×2`/`2×4` as well:**
- On short watchlists (1–4 tickers), an appended `widget_footer.xml` row would render visibly inside the card directly below the last ticker, defeating the goal of a footer-free `2×2`/`2×4` card.
- On long watchlists (11+ tickers), scrolling to the bottom of a whole-row `ListView` would expose a `28dp` non-ticker footer item whose height disagrees with the snapped `rowHeightDp` (`28.5–34.5dp`), breaking whole-row alignment on the final scroll page.
- `TickerService.getCount()` simplifies uniformly across all three providers to `if (it.isEmpty()) 1 else it.size`.

### 1.2 Refresh and Click Affordance Audit (No Silent Removal)

At `b770ead`, manual widget refresh had three triggers:
1. `4×4` header refresh icon (`R.id.refresh`, `setOnClickPendingIntent` → `WidgetRefresh.MANUAL`).
2. Fixed bottom `R.id.caption_bar` tap (`StockWidget.kt:280` → `WidgetRefresh.MANUAL`; `2×4` caption also displayed `↻`).
3. Scrollable `widget_footer.xml` `R.id.footer` tap (`StockWidget.kt:321`, fill-in intent `putExtra("refresh", true)` → `WidgetTapActivity:426` → `WidgetRefresh.enqueue(this, -1)`).

**Where each affordance goes in Round 8c:**

| Affordance / Trigger | `2×2` & `2×4` in Round 8c | `4×4` in Round 8c |
|---|---|---|
| **Tapping any ticker row / widget body** | **Opens `MainActivity`** (`WidgetTapActivity`). `MainActivity` `ON_START` immediately runs a full launch `refresh()` (Round 8 item 4) and pushes updated quotes synchronously to all widgets via `StockWidget.updateAll`. | Unchanged (opens `MainActivity` + launch refresh). |
| **Periodic background refresh** (`WorkManager` `15m / 30m / 60m`, `AlarmManager` `1m / 5m`) | **Unchanged** (`WidgetRefresh.configure`). | Unchanged. |
| **Screen-on / unlock wake refresh** (`ACTION_SCREEN_ON` + `ACTION_USER_PRESENT` → `needsWakeRefresh()` → expedited `QuoteWorker`) | **Unchanged** (`WidgetRefresh.listen`). Runs on all intervals—including `Interval.Manual`—whenever quotes are `>= 60s` old during an active session or past settlement. | Unchanged. |
| **In-widget manual refresh (`↻` / `caption_bar`)** | **Intentionally removed** with the `2×2`/`2×4` footer to reclaim `16.5dp` (+1 whole ticker row). | **Unchanged** (`R.id.refresh` header button + `R.id.caption_bar` tap both dispatch `WidgetRefresh.MANUAL`). |
| **`WidgetTapActivity` `refresh=true` path** | **Retained** in `WidgetTapActivity` (safe no-op for non-empty `2×2`/`2×4`; still works if the empty-watchlist placeholder row uses it). | Unchanged. |

**Explicit trade-off (`Refresh Interval = Manual only`):**
A user who sets `Widget refresh interval` to `Manual only` and places **only** `2×2` or `2×4` widgets (no `4×4` widget) no longer has a launcher-only `↻` button inside the widget. Instead:
- Turning on/unlocking the screen still triggers best-effort wake refresh when quotes are stale during an active session (`WidgetRefresh.listen`).
- Tapping any ticker row opens `market_viewer`, which refreshes immediately on `ON_START` and updates all widgets.
- Placing a `4×4` widget continues to offer the dedicated `↻` header button.

---

## 2. Session Icons on Every Extended Row (`2×2`, `2×4`, `4×4`)

Because the `2×2` and `2×4` footer is removed, **each extended-hours row must identify the active session on its own**—including `2×2` reference, Fold inner, and `132dp` / `152dp` Fold cover.

### 2.1 Icon Vocabulary (Consistent with the App, Distinct at `7–9.5dp`)

| Session | Vector Drawable | Visual Form | Dark Tint (`session.tint`) | Light Tint (`session.tint`) | Rationale |
|---|---|---|---|---|---|
| **Overnight** | `R.drawable.session_overnight` *(existing)* | **Crescent moon** (`☾`) | `#9E9BFF` (Indigo) | `#4338CA` | Existing app vector; unmistakable curved silhouette down to `7dp`. |
| **Pre-Market** | `R.drawable.session_pre_market` *(existing)* | **Sunrise over horizon** (rising arc + 3 upward rays + horizon line) | `#64D2FF` (Cyan) | `#006B9A` | Existing app vector used in `SessionChip`; crisp `2`-unit strokes on `24×24` viewport scale cleanly to `7–9.5dp`. |
| **After Hours** | `R.drawable.session_after_hours` *(refined to `◐`)* | **Twilight half-disc (`◐`)** — filled left semicircle inside a `2.2`-unit circular ring | `#BF94FF` (Violet) | `#6001D2` | Matches the app's own `Session.glyph = "◐"` (`SessionDisplay.kt:34`, `4×4` header/footer, [sessions.md](sessions.md) §4.1). Replaces the near-duplicate sun-over-horizon path in `session_after_hours.xml` so Pre-Market (rays + horizon) and After Hours (half-filled disc) are **100% shape-distinct even without color** at `7–9.5dp`. |

**Refined `session_after_hours.xml` path (`24×24` viewport, `12dp` intrinsic):**
```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="12dp" android:height="12dp" android:viewportWidth="24" android:viewportHeight="24">
    <!-- Outer circle ring (radius 9, stroke 2.2) + filled left half -->
    <path android:fillColor="#FFFFFFFF"
        android:pathData="M12,3A9,9 0,1 0,21 12A9,9 0,0 0,12 3ZM12,5.2A6.8,6.8 0,0 1,18.8 12A6.8,6.8 0,0 1,12 18.8Z" />
</vector>
```
*(Updating `res/drawable/session_after_hours.xml` also brings Compose `SessionChip` into 100% visual unity with the widget rows and `4×4` `◐` header/footer badges.)*

### 2.2 Placement, Alignment & Color Roles Inside the Session Column

```
            ┌────── symbol slot (weight 1) ──────┐┌g1┐┌─── session_col (fixed, end) ───┐┌g2┐┌spark┐┌g3┐┌ price col ┐
2×2 / 2×4:  │SYMBOL                              │    │        [icon] 668.42 −0.14%    │    │ ~~~ │    │    669.37 │
            │                                    │    │                                │    │     │    │  [-1.49%] │
4×4:        │SYMBOL                              │    │        [icon] 668.42 −0.14%    │    │ ~~~ │    │    669.37 │
            │Company name (9.5sp, spans left+col)│    │                                │    │     │    │  [-1.49%] │
```

- **Icon is part of the right-aligned session column:** `[icon] [iconGap] [price] ([%])` sits inside `R.id.session_col` (`gravity="end|center_vertical"`). The last character of every row (the `%` at L0, the last cent digit at L1+) aligns on one right edge directly before `g2` and the sparkline.
- **No level ever drops the icon:** Round 8b's L2 ("drop glyph, tint price") is **removed**. Because the icon is always shown whenever a print exists:
  - **Icon tint**: `session.tint(p)` (`#9E9BFF` / `#64D2FF` / `#BF94FF` Dark; `#4338CA` / `#006B9A` / `#6001D2` Light).
  - **Extended price**: `color.text.secondary` (`#8E8E93` Dark / `#6C6C70` Light) at **every level** (including `132dp` cover L5 and L5-stacked), preserving calm hierarchy against the primary white/black regular price.
  - **Extended `%` (L0 only)**: `p.market(percent, invert).stroke` (`#30D158`/`#FF453A` Dark, `#248A3D`/`#D70015` Light, honoring `invertGainLoss`).
- **Rows without an extended print (`IBKR`, `SPCX`, waiting handoffs):** `R.id.session_col` stays `View.VISIBLE` with the exact same `setMinimumWidth(px(g1 + sessionCol))`; `R.id.session_icon` is `View.GONE` and `R.id.session_quote` is `""`. The sparkline and price block stay at the exact same `x` (±1 px).
- **Regular hours / closed / paused / no prints on any ticker:** `sessionCol = 0`, `g1 = 0`, `R.id.session_col` is `View.GONE` on every row, and the ladder re-runs without the session column (unchanged rule).

### 2.3 `widget_row.xml` & `RemoteViews` Binding (API 26–35 Safe)

Why an `ImageView` bitmap (`R.id.session_icon`) beats inline Unicode (`☾`, `☀\uFE0E`, `◐`) inside `TextView`:
1. Zero OEM color-emoji substitution (Samsung One UI frequently overrides `☀` or shifts `☾` baseline).
2. Exact deterministic width in `WidgetFit.kt` (`px(iconDp) + px(iconGapDp) + ceil(measureText(priceAndChange))`), independent of fallback font metrics.
3. Works identically on API 26–35 via `setImageViewBitmap` (rendering the tinted vector drawable once per `WidgetRowSet` at `(iconDp * density).roundToInt()` — ~`2 KB` per icon) and `setInt(R.id.session_col, "setMinimumWidth", fit.sessionPx + gap)` (remotable on all API levels).

| View in `widget_row.xml` | Round 8b (`b770ead`) | Round 8c |
|---|---|---|
| `line1` (`LinearLayout`) | `gravity="center_vertical"`, `baselineAligned="true"` | `gravity="center_vertical"`, **`baselineAligned="false"`** (centers `[icon][price]` vertically against the bold symbol). |
| `R.id.symbol` | `0dp`, `weight="1"`, `gravity="start"` | Unchanged. |
| `R.id.session_col` *(new wrapper)* | *(none — bare `TextView`)* | Horizontal `LinearLayout`, `wrap_content`, `gravity="end|center_vertical"`. Runtime: `setMinimumWidth(fit.sessionPx + gap)`, `setViewPadding(gap, 0, 0, 0)`. `VISIBLE` whenever `!fit.stacked && fit.sessionPx > 0`; `GONE` otherwise. |
| `R.id.session_icon` *(new)* | *(none)* | `ImageView` (`wrap_content`), inside `R.id.session_col` left of `R.id.session_quote`. Bound to cached tinted vector `Bitmap` (`iconDp × iconDp`) with `paddingEnd = iconGap`; `GONE` on rows without a print. |
| `R.id.session_quote` | `setWidth(fit.sessionPx + gap)`, `gravity="end"` | Inside `R.id.session_col`, `wrap_content`, `gravity="end"`, `ellipsize="none"`, `tnum`. Displays `"668.42 −0.14%"` (L0) or `"668.42"` (L1+), or `""` when no print. |
| `R.id.stacked_row` *(wraps `stacked_icon` + `stacked_quote`)* | Bare `R.id.stacked_quote` | Horizontal `LinearLayout` (`gravity="end|center_vertical"`, `marginTop="1dp"`) beneath `R.id.chart` for L5-stacked overflow only, so even extreme overflow retains `[icon] 1234.56`. |
| `R.id.company` | `10.5sp`, `4×4` only | **`9.5sp`**, `4×4` only (unchanged line-2 span across `symbol + g1 + session_col`). |
| `R.id.chart` & `R.id.numbers` | Always `VISIBLE`, fixed widths | Unchanged architecture; updated compact dimensions in §3. |

---

## 3. Compact Typography, Width-Fit Ladder & Whole-Row Math

### 3.1 Base Typography Comparison (Round 8b → Round 8c, `COMPLEX_UNIT_DIP`)

| Element | `2×2` (8b → **8c**) | `2×4` (8b → **8c**) | `4×4` (8b → **8c**) |
|---|---|---|---|
| **Symbol** (Bold) | `14 → 12.5` | `15 → 13.5` | `15 → 13.5` |
| **Session icon** (tinted vector) | *(dropped at L2+)* → **`8.5dp`** (`7.0–8.5dp` by level) | `~9.2dp` glyph → **`9.5dp`** (`8.5–9.5dp`) | `~9.2dp` glyph → **`9.5dp`** (`8.5–9.5dp`) |
| **Session text** (Medium `tnum`) | `10.5 → 9.5` | `11.5 → 10.5` | `11.5 → 10.5` |
| **Company** (Regular, line 2) | *(never)* | *(never)* | `10.5 → 9.5` |
| **Regular price** (SemiBold `tnum`) | `13 → 11.5` (`LH ~13.5`) | `13.5 → 12` (`LH ~14.1`) | `14 → 12.5` (`LH ~14.7` + `1dp` pad) |
| **`%` capsule** (SemiBold `tnum`) | `48×15.5 @ 10` → **`43×13.5 @ 9`** (`r 4`, pad `3`) | `62×15.5 @ 10.5` → **`56×13.5 @ 9.5`** (`52` W3, `r 4`, pad `4`) | `64×17 @ 11` → **`58×15 @ 10`** (`54` W3, `r 4.5`, pad `4`) |
| **Sparkline base** | `28×16` → **`28×15`** (inline floor `16×13`) | `56×20` (`48×18`) → **`54×18` (`48×17` `< 330dp`)**, floor `40×15` | `58×21` (`50×19`) → **`56×19` (`50×18` `< 330dp`)**, floor `40×16` |
| **Right-column content height** | `31.5dp` → **`27.0dp`** | `31.5dp` → **`27.6dp`** | `34.5dp` → **`30.7dp`** (left `27.9dp`) |
| **Whole-row `minRowDp`** | `32.0dp` → **`28.0dp`** | `32.0dp` → **`28.0dp`** | `37.0dp` → **`33.0dp`** |

*(With `includeFontPadding="false"`, Roboto `ascent + descent ≈ 1.172 × textSize`: `11.5sp` = `13.5dp` + `13.5dp` cap = `27.0dp ≤ 28.0dp`; `12sp` = `14.1dp` + `13.5dp` cap = `27.6dp ≤ 28.0dp`; `4×4` `12.5sp` = `14.7dp` + `1.0dp` pad + `15.0dp` cap = `30.7dp ≤ 33.0dp`, with natural descent providing `~1.5dp` visual separation above the capsule.)*

### 3.2 `2×2` (`WidgetSize.Small`) Width-Fit Ladder (`L0–L5`)

Every level keeps the **session icon**, **full-precision price with cents**, and **sparkline**. Only L0 includes the session `%`; L1 drops `%`; L2–L5 step fonts, icon size, gaps, and (only at L4–L5) sparkline floor down.

| Level | Session column content | Symbol | Session | Icon / gap | Price | `%` capsule (`W×H`, font, pad) | Sparkline (expands to `28`) | Gaps `g1/g2/g3` |
|---|---|---|---|---|---|---|---|---|
| **L0** | `[icon] 668.42 −0.14%` | `12.5` Bold | `9.5` | `8.5 / 1.5` | `11.5` | `43×13.5`, `9sp`, pad `3` | `28×15` | `4 / 5 / 5` |
| **L1** | `[icon] 668.42` | `12.5` | `9.5` | `8.5 / 1.5` | `11.5` | `43×13.5`, `9sp`, pad `3` | `28×15` | `4 / 5 / 5` |
| **L2** | `[icon] 668.42` | `11.5` | `9.0` | `8.0 / 1.5` | `11.0` | `39×13.5`, `8.5sp`, pad `3` | `28×15` | `3 / 4 / 4` |
| **L3** | `[icon] 668.42` | `11.0` | `8.5` | `7.5 / 1.0` | `10.5` | `36×13.5`, `8sp`, pad `3` | `28×15` | `2 / 3 / 3` |
| **L4** | `[icon] 668.42` | `10.0` | `8.0` | `7.5 / 1.0` | `10.0` | `33×13.0`, `8sp`, pad `2` | **`24×14`** (+spare → `28`) | `2 / 2 / 2` |
| **L5** | `[icon] 668.42` *(full precision)* | `8.5` | `7.5` | `7.0 / 1.0` | `8.5` | `28×13.0`, `7sp`, pad `2` | **`16×13`** floor (+spare → `28`) | `1 / 2 / 2` |

*L5-stacked overflow fallback:* identical trigger to Round 8b (`width < 240dp`, `sessionCol > 0`, `symbolSlot < 0.85 × need` — e.g. 4-digit prices on `132dp` or `< 126dp` down to `minWidth 110dp`). Moves `[icon 7dp] 1234.56` (`8.5sp` secondary + tinted icon, end-aligned) into `R.id.stacked_row` directly beneath a `28×11dp` sparkline inside the fixed-width middle column (`11 + 1 + 10 = 22dp ≤ 28dp`; symbol recovers to `10.5sp`, falling back to `8.5sp` if still tight). Never drops cents, never hides the sparkline, and never drops the session icon.

### 3.3 `2×4` (`Medium`) and `4×4` (`Large`) Width-Fit Ladder (`L0–L4`)

`P` = `12.0` (`2×4`) / `12.5` (`4×4`); `Chg` = `9.5` (`2×4`) / `10.0` (`4×4`); `CapH` = `13.5` (`2×4`) / `15.0` (`4×4`).
`C` / `col`: `2×4` `56 / 58` (`52 / 54` below `290dp`); `4×4` `58 / 62` (`54 / 56` below `290dp`).
`S`: `2×4` `54×18` (`48×17` below `330dp`); `4×4` `56×19` (`50×18` below `330dp`).

| Level | Session column content | Symbol | Session | Icon / gap | Price / `%` | Capsule / col | Sparkline | Gaps `g1/g2/g3` |
|---|---|---|---|---|---|---|---|---|
| **L0** | `[icon] 668.42 −0.14%` | `13.5` Bold | `10.5` | `9.5 / 2.0` | `P` / `Chg` | `C` / `col` | `S` | `6 / 8 / 8` |
| **L1** | `[icon] 668.42` | `13.5` | `10.5` | `9.5 / 2.0` | `P` / `Chg` | `C` / `col` | `S` | `6 / 8 / 8` |
| **L2** | `[icon] 668.42` | `12.5` | `10.0` | `9.0 / 1.5` | `P−0.5` / `Chg−0.5` | `C−4` / `col−4` | `S` | `5 / 6 / 6` |
| **L3** | `[icon] 668.42` | `12.0` | `9.5` | `8.5 / 1.5` | `P−1.0` / `Chg−1.0` | `C−8` / `col−8` | `44×16` (`44×17` 4×4) | `4 / 5 / 5` |
| **L4** | `[icon] 668.42` | `11.5` | `9.0` | `8.5 / 1.5` | `P−1.0` / `Chg−1.0` | `C−10` / `col−10` | **`40×15`** (`40×16` 4×4) | `4 / 4 / 4` |

*(Narrow-resized `2×4`/`4×4` `< 240dp`: append `2×2` `L2–L5` to the candidate list, matching Round 8b.)*

### 3.4 Updated Whole-Row Formula (All Sizes, Zero Half Rows)

```kotlin
private fun available(extended: Boolean) =
    height - top - bottom - headerHeight - if (header && extended) 16.5f else 0f

fun visibleRows(extended: Boolean) =
    ((available(extended) + .5f) / if (header) 33.5f else 28.5f).toInt().coerceAtLeast(1)

fun rowHeight(extended: Boolean): Float {
    val count = visibleRows(extended)
    val exact = (available(extended) - (count - 1) * .5f) / count
    return kotlin.math.floor(2f * exact).coerceIn(0f, 80f) / 2f // 0.5dp steps, capped at 40.0dp
}
```

- Removing `if (header && exact > 39f) return 37f` brings `4×4` into the same clean whole-row contract (`33.0–40.0dp`, zero half-cut bottom rows; any `0–3.5dp` remainder absorbed evenly into `top`/`bottom` padding).
- Verified continuously across every integer height `130..220dp` (`2×2` & `2×4`) and `280..420dp` (`4×4`) at both `R = 24dp` (Pixel) and `R = 28dp` (One UI): **0 half-cut rows** and **0 `< 12dp` slivers**.
- `Cell.horizontal`, `Cell.top`, `Cell.bottom` (corner-derived insets from `system_app_widget_background_radius`) are **100% unchanged**.

---

## 4. Per-Window Font Sizes & Column Budgets (Default Watchlist)

Default watchlist (`VOO QQQ IBKR NVDA SPCX AMD AAPL GOOG AMZN META TSLA`, 3-digit prices, widest 4-char symbol `AMZN`). Widths measured from Roboto Medium `hmtx` (`Bold = 1.03×`, verified stable through `1.06×`).

### 4.1 `2×2` (`Small`) — Extended & Regular

| Device & Window (`W×H dp`, `R`) | Inner `dp` | Extended Level & Fonts (`sym / sess / price / %`) | Icon (`dp`) · `sessCol` | Sparkline (`W×H`) | `priceCol` / Cap | Gaps `g1/g2/g3` | `slot / need` | Regular Level & Fonts (`sym / price / %`, spark) |
|---|---|---|---|---|---|---|---|---|
| **Pixel ref** `168×162` (`R=24`) | `144` | **L3** · `11 / 8.5 / 10.5 / 8` | `7.5` · `36` | `28×15` | `36` / `36×13.5` | `2/3/3` | `36 / 33` | **L0** · `12.5 / 11.5 / 9`, spark `28×15` |
| **One UI ref** `168×162` (`R=28`) | `142` | **L3** · `11 / 8.5 / 10.5 / 8` | `7.5` · `36` | `28×15` | `36` / `36×13.5` | `2/3/3` | `34 / 33` | **L0** · `12.5 / 11.5 / 9`, spark `28×15` |
| **Fold inner portrait** `168×200` (`R=28`) | `142` | **L3** · `11 / 8.5 / 10.5 / 8` | `7.5` · `36` | `28×15` | `36` / `36×13.5` | `2/3/3` | `34 / 33` | **L0** · `12.5 / 11.5 / 9`, spark `28×15` |
| **Fold inner landscape** `196×156` (`R=28`) | `170` | **L1** · `12.5 / 9.5 / 11.5 / 9` | `8.5` · `40` | `28×15` | `43` / `43×13.5` | `4/5/5` | `45 / 37` | **L0** · `12.5 / 11.5 / 9`, spark `28×15` |
| **Fold cover 4×5** `152×180` (`R=28`) | `128` | **L4** · `10 / 8 / 10 / 8` | `7.5` · `34` | `25×14` (`24` floor) | `33` / `33×13.0` | `2/2/2` | `30 / 30` | **L0** · `12.5 / 11.5 / 9`, spark `28×15` |
| **Fold cover 5×6** `132×140` (`R=28`) | `108` | **L5** · `8.5 / 7.5 / 8.5 / 7` | `7.0` · `32` | **`18×13`** (`16` floor, `16–18` by font) | `28` / `28×13.0` | `1/2/2` | `25 / 25` | **L3** · `11 / 10.5 / 8`, spark `28×15` |

*Cover `132×140` arithmetic (`108dp` inner):* `AMZN (25.0–25.7)` + `g1 (1)` + `sessCol (7.0 icon + 1.0 gap + 23.4 "668.42" = 32)` + `g2 (2)` + `spark (16 floor, +1–2 spare → 17–18)` + `g3 (2)` + `priceCol (28, fits "669.37" 27.3dp and "+2.10%" 27.6dp)` = `106–108dp`. Full-precision price, session icon, and sparkline all fit on one line with zero ellipsis.

### 4.2 `2×4` (`Medium`) and `4×4` (`Large`) — Extended & Regular

| Device & Window (`2×4` / `4×4`) | `2×4` Extended (`level · fonts · icon · sessCol · spark · slot`) | `4×4` Extended (`level · fonts (+9.5 comp) · icon · sessCol · spark · slot`) | Regular (both) |
|---|---|---|---|
| **Pixel ref** `336×162` / `336×346` (`R=24`) | **L0** · `13.5/10.5/12/9.5` · `9.5` · `79` · `54×18` · `99` | **L0** · `13.5/10.5/12.5/10` · `9.5` · `79` · `56×19` · `93` | **L0** (base fonts) |
| **One UI ref** `336×162` / `336×346` (`R=28`) | **L0** · `13.5/10.5/12/9.5` · `9.5` · `79` · `54×18` · `97` | **L0** · `13.5/10.5/12.5/10` · `9.5` · `79` · `56×19` · `91` | **L0** (base fonts) |
| **Fold inner port** `344×200` / `344×408` | **L0** · `13.5/10.5/12/9.5` · `9.5` · `79` · `54×18` · `105` | **L0** · `13.5/10.5/12.5/10` · `9.5` · `79` · `56×19` · `99` | **L0** (base fonts) |
| **Fold inner land** `396×156` / `396×320` | **L0** · `13.5/10.5/12/9.5` · `9.5` · `79` · `54×18` · `157` | **L0** · `13.5/10.5/12.5/10` · `9.5` · `79` · `56×19` · `151` | **L0** (base fonts) |
| **Fold cover 4×5** `312×180` / `312×368` | **L0** · `13.5/10.5/12/9.5` · `9.5` · `79` · `48×17` · `79` | **L0** · `13.5/10.5/12.5/10` · `9.5` · `79` · `50×18` · `73` | **L0** (base fonts) |
| **Fold cover 5×6** `268×140` / `268×292` | **L0** (`slot 41/40`; **L1** `sessCol 45, slot 75` if device Bold wider) · `48×17` | **L1** · `13.5/10.5/12.5/10` · `9.5` · `45` · `50×18` · `71` | **L0** (base fonts) |

---

## 5. Whole-Row Counts Per Size & Window (Overnight vs Regular)

| Device & Launcher Grid | `R` | `2×2` & `2×4` Height | `2×2` & `2×4` **Overnight** *(8b → **8c**)* | `2×2` & `2×4` **Regular** *(8b → **8c**)* | `4×4` Height | `4×4` **Overnight** *(8b → **8c**)* | `4×4` **Regular** *(8b → **8c**)* |
|---|---|---|---|---|---|---|---|
| **Pixel Ref (`4×5`/`5×5`)** | `24` | `162` | `4` → **`5` whole** (`29.0dp`, `v=7/8`) | `4` → **`5` whole** (`29.0dp`, `v=7/8`) | `346` | `7+peek` → **`8` whole** (`35.5dp`, `v=7/8`) | `8` → **`9` whole** (`33.0dp`, `v=8/9`) |
| **One UI Ref (`4×5`/`5×5`)** | `28` | `162` | `4` → **`5` whole** (`28.5dp`, `v=8/9`) | `4` → **`5` whole** (`28.5dp`, `v=8/9`) | `346` | `7+peek` → **`8` whole** (`35.0dp`, `v=9/10`) | `8` → **`9` whole** (`33.0dp`, `v=8/9`) |
| **Fold Cover `5×6` (Densest)** | `28` | `140` | `3` → **`4` whole** (`30.5dp`, `v=8/9`) | `3` → **`4` whole** (`30.5dp`, `v=8/9`) | `292` | `6` → **`7` whole** (`33.0dp`, `v=7/7`) | `6+peek` → **`7` whole** (`35.0dp`, `v=8/9`) |
| **Fold Cover `4×5` (Default)** | `28` | `180` | `4` → **`5` whole** (`32.0dp`, `v=9/9`) | `5` → **`5` whole** (`32.0dp`, `v=9/9`) | `368` | `8` → **`9` whole** (`33.5dp`, `v=9/10`) | `8+peek` → **`9` whole** (`35.5dp`, `v=8/9`) |
| **Fold Inner Portrait** | `28` | `200` | `5` → **`6` whole** (`30.0dp`, `v=8/9`) | `5` → **`6` whole** (`30.0dp`, `v=8/9`) | `408` | `9` → **`10` whole** (`34.0dp`, `v=9/10`) | `9+peek` → **`10` whole** (`36.0dp`, `v=8/8`) |
| **Fold Inner Landscape** | `28` | `156` | `3` → **`4` whole** (`34.5dp`, `v=8/9`) | `4` → **`4` whole** (`34.5dp`, `v=8/9`) | `320` | `7` → **`7` whole** (`37.0dp`, `v=7/7`) | `7+peek` → **`8` whole** (`34.0dp`, `v=8/9`) |

Key properties:
- Every single `2×2` and `2×4` window gains **+1 whole Overnight row** (`4→5` ref, `3→4` cover `5×6`, `4→5` cover `4×5`, `5→6` inner portrait, `3→4` inner landscape).
- On `2×2` and `2×4`, **Overnight and Regular have identical whole-row counts and row heights** — zero vertical reflow when the market opens or closes.
- On `4×4`, header and footer stay unchanged, while the compact row height (`33.0dp` floor) eliminates half-cut peek rows and yields `+1` whole row on 5 of 6 Overnight windows and all 6 Regular windows.

---

## 6. Corner Safety Proof (`R = 28dp` One UI, No Footer on `2×2` / `2×4`)

- `hInset` (`13dp` standard, `12dp` on `< 155dp` / `< 290dp`) and base `vInset` (`8dp` at `R = 28dp`, `7dp` at `R = 24dp`) are unchanged.
- **Container safe-box clearance:** `(13, 8)` → $\sqrt{(28-13)^2 + (28-8)^2} = 25.00\text{ dp} < 28.00\text{ dp}$ (`3.0dp` radial clearance); `132×140` cover `(12, 8)` → $\sqrt{16^2 + 20^2} = 25.61\text{ dp} < 28.00\text{ dp}$ (`2.4dp` box clearance).
- **Bottom-row ink clearance without footer:**
  - `168×162` One UI ref (`rowH = 28.5dp`, `bottomPad = 9dp`, right col `27.0dp` centered → capsule bottom `y = 9.75dp` from bottom edge, `x = 13dp` from right edge): $\sqrt{15^2 + 18.25^2} = 23.62\text{ dp} < 28.00\text{ dp}$ → **`4.38dp` radial clearance** (`~5.9dp` from the capsule's `4dp` rounded corner).
  - `132×140` Fold cover (`rowH = 30.5dp`, `bottomPad = 8.5dp`, right col `23.0dp` centered → capsule bottom `y = 12.25dp`, `x = 12dp`): $\sqrt{16^2 + 15.75^2} = 22.45\text{ dp} < 28.00\text{ dp}$ → **`5.55dp` radial clearance**.
  - Bottom-left symbol is vertically centered inside the last row (`y ≥ 15.8dp` from bottom edge) → **`≥ 8.5dp` radial clearance**.
- Scroll pill (`2.5×24dp`, `marginEnd = 4dp`, `marginTop = max(top + 16, radius)`) stays along the straight right edge below the top-right corner arc (`≥ 28dp` on One UI).

---

## 7. Implementation & Test Expectations

### 7.1 Implementation Notes (`StockWidget.kt`, `WidgetFit.kt`, `widget_row.xml`, `session_after_hours.xml`)
- `StockWidget.kt`:
  - `Cell.available(extended)`: subtract `16.5f` **only when `header && extended`**.
  - `Cell.visibleRows(extended)`: divisor `if (header) 33.5f else 28.5f`.
  - `Cell.rowHeight(extended)`: remove `if (header && exact > 39f) return 37f` so `4×4` also snaps cleanly to whole rows (`<= 40.0dp`).
  - `Cell.rowPixels(extended, density)`: subtract `px(16) + divider` only when `header && extended`.
  - `StockWidget.frame()`: set `R.id.caption_bar` and `R.id.caption_rule` visible only when `cell.header && market.showWidgetCaption`. Only bind `setOnClickPendingIntent(R.id.caption_bar, ...)` when `cell.header` (or leave harmlessly on the `GONE` view).
  - `TickerService.getCount()`: `dataset.state.tickers.let { if (it.isEmpty()) 1 else it.size }`.
  - `sessionLine(quote, schedule, level)`: return `WidgetSessionLine(session = print.session, price = formatPrice(print.price), change = change)` where `change` is non-null only at `level == 0`; **never drop the session icon** at any level.
  - `WidgetRowSet`: render cached tinted vector `Bitmap` per `(Session, iconPx, tint)` from `session.icon` (`R.drawable.session_overnight`, `R.drawable.session_pre_market`, `R.drawable.session_after_hours`) and bind `R.id.session_col` / `R.id.session_icon` / `R.id.session_quote` (and `R.id.stacked_row` / `R.id.stacked_icon` / `R.id.stacked_quote` when `fit.stacked`). Keep `R.id.company` at `9.5f` on `4×4` only.
- `WidgetFit.kt`:
  - Add `val icon: Float, val iconGap: Float` to `RowStyle` and update `smallStyles` (`L0–L5`) and `Cell.styles()` (`L0–L4`) to §3.2–§3.3.
  - Measure session column width as `if (hasAnyPrint) (style.icon * density).roundToInt() + (style.iconGap * density).roundToInt() + widest(medium, style.session) { sessionLine(...)?.text } else 0`.
  - Update `L5-stacked` fallback to `symbol = 10.5f, session = 8.5f, icon = 7f, iconGap = 1f, sparkWidth = 28, sparkHeight = 11`.
- `res/drawable/session_after_hours.xml`: update path to the crisp `◐` twilight half-disc (§2.1).

### 7.2 Updated Test Expectations
- **`WidgetSessionLineTest` (JVM)**:
  - For quote `101.25`, `+1.25%` across `OVERNIGHT`, `PRE_MARKET`, `AFTER_HOURS`: `session == print.session` at **every level (`L0–L5`)**; `text == "101.25 +1.25%"` at `L0` and `"101.25"` at `L1–L5` (full precision, cents never dropped; icon is separate `session` property, always present).
- **`WidgetPreviewTest` (instrumented)**:
  - `overnightFramesKeepTradeDateAndRegularCapsuleAcrossMidnight`: assert `R.id.caption_bar` and `R.id.caption_rule` are **`View.GONE`** on `Small` (`2×2`) and `Medium` (`2×4`), and **`View.VISIBLE`** on `Large` (`4×4`) with unchanged copy (`Close · Fri Dec 4` | `☾ Mon Dec 7 trading day`).
  - `denseRowsFitReferenceAndCoverCellsAtMdpiAndXxhdpi`: assert new whole-row counts from §5 (`5` on `168×162`/`336×162`, `4` on `132×140`/`268×140`, `5` on `152×180`, `6` on `168×200`, `4` on `196×156`, `8` on `336×346` ext / `9` reg, `7` on `268×292`, etc.); assert `R.id.session_icon` is `View.VISIBLE` on every row with an active print (including `132×140` cover) and `View.GONE` on `IBKR` (no print) while `leftInRow(R.id.chart)` and right edge of `R.id.session_col` remain constant (±1 px) across all rows.
  - `recycledRowsFollowTheCurrentSessionAndRestoreTheRegularLayout`: verify `R.id.session_icon` switches cleanly across `OVERNIGHT` → `PRE_MARKET` waiting (hidden) → `PRE_MARKET` active → `REGULAR` (`session_col` `GONE`) → `AFTER_HOURS` → `PAUSED` (`session_col` `GONE`).
  - `minimumLauncherWidthKeepsWideSessionPricesUnderTheSparkline`: assert `R.id.stacked_row` and `R.id.stacked_icon` are `View.VISIBLE` with `"12345.89"` on `AMZN` and empty on `X` with aligned chart x.
  - `HostedWidgetTest`: verify `TickerService.getCount() == tickers.size` on non-empty `2×2`/`2×4` (no `widget_footer.xml` row) and screen-on wake refresh (`widget-screen-on`) still enqueues unchanged.

---

## 8. Mockups (`docs/design/mockups/`, `@2x` PNG in `png/`, each `< 300 KB`)

| Mockup | Shows |
|---|---|
| [widget-2x2-nofooter-overnight-dark](mockups/widget-2x2-nofooter-overnight-dark.html) · [light](mockups/widget-2x2-nofooter-overnight-light.html) | `2×2` without footer, Overnight with crescent moon on every row: Pixel/One UI ref `168×162` (**5 whole**, L3), Fold inner portrait `168×200` (**6 whole**, L3), Fold inner landscape `196×156` (**4 whole**, L1). `IBKR` empty cell, sparkline aligned. |
| [widget-2x2-cover-nofooter-overnight-dark](mockups/widget-2x2-cover-nofooter-overnight-dark.html) · [light](mockups/widget-2x2-cover-nofooter-overnight-light.html) | `2×2` Fold cover without footer, Overnight with moon restored: `132×140` (**4 whole**, L5, `7dp` moon + full `668.42` + `18×13` sparkline) and `152×180` (**5 whole**, L4, `7.5dp` moon + `25×14` sparkline). |
| [widget-2x4-nofooter-overnight-dark](mockups/widget-2x4-nofooter-overnight-dark.html) · [light](mockups/widget-2x4-nofooter-overnight-light.html) | `2×4` without footer, Overnight with moon: ref `336×162` (**5 whole**, L0) and Fold cover `268×140` (**4 whole**, L0/L1). |
| [widget-4x4-icons-overnight-dark](mockups/widget-4x4-icons-overnight-dark.html) · [light](mockups/widget-4x4-icons-overnight-light.html) | `4×4` with **unchanged header and footer**, compact fonts, moon icon on every extended row, company line 2 (`9.5sp`): ref `336×346` (**8 whole**, L0) and Fold cover `268×292` (**7 whole**, L1). |
| [widget-sessions-pre-post-dark](mockups/widget-sessions-pre-post-dark.html) · [light](mockups/widget-sessions-pre-post-light.html) | Pre-Market (sunrise icon, cyan `#64D2FF`/`#006B9A`) and After Hours (twilight half-disc `◐`, violet `#BF94FF`/`#6001D2`) examples across `2×2` (`168×162` & `132×140` cover) and `2×4` (`336×162`), no footer, showing all three icon silhouettes side-by-side. |

---

## 9. Supersessions

- [round8b-widget-columns.md](round8b-widget-columns.md) §1.2 ("From L2 on there is no glyph, so the price itself takes `session.tint(p)`") → **superseded by §2 here** (session icon is never dropped; extended price stays `color.text.secondary`).
- [round8b-widget-columns.md](round8b-widget-columns.md) §2.1–§2.3 (ladder tables, `32dp`/`37dp` row floors, unchanged footer) → **superseded by §1 & §3 here** (`2×2`/`2×4` footer removed, `28dp`/`33dp` row floors, compact fonts, whole rows on all sizes).
- [round8b-widget-columns.md](round8b-widget-columns.md) §4–§5 (per-device levels and `132dp` cover arithmetic) → **superseded by §4–§5 here**.
- [widgets.md](widgets.md) §3.4 / §3.5.4 / §3.5.5 / §3.6 (`2×2`/`2×4` caption bars, `widget_footer.xml` refresh row, `32dp`/`37dp` row counts) → **amended by §3.7 in [widgets.md](widgets.md)** pointing to this document.
