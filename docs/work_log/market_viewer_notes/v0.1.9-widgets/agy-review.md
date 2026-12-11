# Widget Design Review (v0.1.9 Round 8b) — Antigravity Review

**Status: ADJUSTED**

Reviewed repo `/home/zyin/dev/market_viewer` (design commit `6e5962f`, plus implementation commit `28deef0` and Pixel 6 API 35 emulator captures in `docs/screenshots/v0.1.9-widgets/`). Version stays **0.1.9** (`versionCode 10`). No Kotlin files were edited, no commits or pushes were made, and no remotes were touched; doc adjustments under `docs/design/**` are left uncommitted.

---

## 1. Decision on the `132dp` Fold Cover (`132×140dp`, inner `108dp`)

**Chosen: L6 Full-Precision Inline Shrink (primary), with Session-Under-Sparkline as L6 Overflow Fallback only. Cents are NEVER dropped.**

- **Rejected:** Claude Code's L6 cents-dropping compact session price (`≥ 100 → %.0f`, e.g., `668.42 → 668`, `formatCompactSessionPrice()`). Removed completely from the spec, tables, test expectations, and mockup.
- **Primary L6 (full-precision inline):**
  - Typography & gaps: symbol **`9sp`** Bold, session **`8sp`** Medium (`tnum`, tinted, full precision `668.42`), regular price **`9.5sp`** SemiBold (`LH 12.5`), `%` capsule **`31×14dp @ 7.5sp`** (`pad 2dp`), gaps **`2 / 2 / 2`**.
  - Sparkline: **`16×14dp`** inline floor **plus spare-width expansion** (`min(baseSparkW − sparkW, floor(symbolSlot − need))`). Because `103.9dp ≤ 108dp` leaves `+4.1dp` spare even for `AMZN`, the sparkline expands back to **`~18–20×14dp`** rather than sitting at `16dp`.
  - **Why full-precision inline wins over session-under-sparkline as primary for `132dp` cover:**
    1. Preserves Zhuo's required 4-column order (**symbol · session quote · sparkline · regular price block**) and single right-aligned session column directly before the sparkline on every widget size.
    2. Verified visually on real Pixel 6 API 35 emulator renders (`after-2x2-cover-overnight-en-dark.png`, `after-2x2-cover-overnight-zh-light.png`): crisp, readable, zero clipping, zero ellipsis, clear trend line, `3` whole rows, corner-safe (`27.5dp ≤ 32dp` right column height).
    3. Avoids a jarring layout paradigm switch between `152dp` (`4×5`, L5) and `132dp` (`5×6`, L6) Fold cover grids.
- **Overflow fallback (L6-stacked — session under sparkline):**
  - Activates **only** on narrow widgets (`width < 240dp`, session active) when even L6 full-precision inline leaves `symbolSlot < 0.85 × need` — e.g., 4-digit prices (`1234.56`, which add `~10dp` across session + price) on `132dp`, or a launcher resizing a widget below `126dp` (down to `minWidth 110dp`).
  - Moves the full-precision session price (`9.5sp`, tinted, end-aligned) into `R.id.stacked_quote` directly below a **`28×12dp`** sparkline inside a fixed-width middle column (`max(sessionCol, sparkW)`), letting symbol recover to `11.5sp` (or `9sp` if still tight). Middle-column height is `12 + 1 + 11 = 24dp ≤ 32dp` (whole-row and corner-safe). Rows without a print keep the fixed middle-column width so the sparkline never shifts.

---

## 2. Review of Zhuo's Requirements

### Requirement 1 — Sparkline never dropped, largest possible fonts, whole rows, corner-safe
- **Confirmed (L0–L5):** Deleting old L2/L3 (hidden sparkline) and old L4 (stacked under symbol, hidden sparkline) is sound. Priority order (`drop session % → drop glyph → shrink fonts & gaps → narrow sparkline as last resort`) matches requirements.
  - `168×162` Pixel ref & `168×200` Fold inner portrait → **L4** (`12 / 9.5 / 12`, sparkline `28×16`, 4 / 5 whole rows). Verified in mockups and emulator renders.
  - `196×156` Fold inner landscape → **L2** (`14 / 10.5 / 13`, sparkline `28×16`, 3 whole rows).
  - `152×180` Fold cover `4×5` → **L5** (`11 / 9 / 11`, sparkline `24×15` + spare width, 4 whole rows).
  - Regular hours (no row with extended print) removes the session column widget-wide so fonts recover (`168dp` ref returns to L0 `14sp`; `132dp` cover returns to L5 `11sp` with sparkline expanding back to `28×15`).
  - Whole-row formula (`32dp` min on 2×2/2×4, `37dp` on 4×4) and `system_app_widget_background_radius` corner insets (`13dp`/`12dp` H, `8dp` V) remain intact.
- **Adjusted (L6 & spare-width expansion):** Replaced compact-price L6 with full-precision inline L6 + spare-width sparkline expansion + L6-stacked overflow fallback + narrow-resized 2×4/4×4 (`< 240dp`) fallback to Small L3–L6.

### Requirement 2 — Right-aligned session column across 2×2, 2×4, 4×4
- **Confirmed:**
  - Fixed-width end-aligned `R.id.session_quote` directly before `R.id.chart`, pinned `R.id.price` (`priceCol`) and `R.id.change` (`cap`), and `0dp`/`weight 1` `R.id.symbol` align the session right edge and sparkline left edge across every row.
  - Rows without an extended print (`IBKR`, `SPCX`, waiting handoffs) keep the fixed-width column with `""`, preventing any sparkline shift.
  - 4×4 keeps the company name on line 2 spanning `symbolSlot + g1 + sessionCol` with zero conflict.
  - 2×4 and 4×4 stay at **L0** (`sessionCol 88dp`) everywhere except the `268dp` cover, which cleanly steps to **L1** (`sessionCol 48dp`).
- **Adjusted (measurement & waiting spec alignment):**
  - Standardized §3.1 on measuring actual formatted `displayText` strings once per dataset in device pixels (including `☀\uFE0E` text-presentation selector so Android does not render a wide color emoji) rather than synthetic `+8.88%` templates that waste precious dp on tight 2×2 rows.
  - Standardized pre-market/post-market waiting rows (no current print) as reserving an empty cell (`""`), matching `StockWidget.kt` (`activePrint == null`) and eliminating stale H3 `Awaiting` width assumptions from the column spec.

---

## 3. Mockup Review

| Mockup | Verdict | Notes |
|---|---|---|
| `widget-2x2-sparkline-sessioncol-overnight-dark` / `light` | **CONFIRMED** | Clean L4 (`168×162`, `168×200`) and L2 (`196×156`). Sparkline on all rows, right-aligned session column, empty `IBKR` cell without shift, corner-safe. |
| `widget-2x2-cover-sparkline-overnight-dark` | **ADJUSTED** | Previously showed rejected whole-dollar `668` / `517` at L6. Updated HTML and re-rendered `@2x` PNG (`233 KB < 300 KB`) to show full-precision L6 (`668.42`, `517.10`, `sym 9 · full sess 8 · spark 20×14` expanded from `16dp` floor) beside `152×180` L5. |
| `widget-2x4-sessioncol-overnight-dark` / `light` | **CONFIRMED** | Clean L0 (`336×162`, col `88dp`) and L1 (`268×140`, col `48dp`), exact alignment across `VOO`/`QQQ`/`IBKR`/`AMZN`. |
| `widget-4x4-sessioncol-overnight-dark` | **CONFIRMED** | Clean L0 (`336×346`) and L1 (`268×292`), right-aligned session column on line 1, company name on line 2 with no conflict. |

---

## 4. Exact Uncommitted Edits Made under `docs/design/**`

1. **`docs/design/round8b-widget-columns.md`**:
   - Reconciled the entire body (§§0, 1.1, 2, 2.1, 2.3, 3.1, 3.4, 4, 5.1, 7, 8, 9) with the Review & Implementation Amendment so no stale compact-price L6 rules (`668`, `formatCompactSessionPrice()`, `20dp` floor, `101.25 → "101"` tests, "needs Zhuo's sign-off") contradict the approved full-precision design.
   - Documented L6 full-precision inline (`9 / 8 / 9.5 / 7.5`, gaps `2/2/2`, `16×14` floor + spare-width expansion to `~18–20×14`), L6-stacked overflow fallback (`R.id.stacked_quote` under `28×12` sparkline when `symbolSlot < 0.85 × need`), narrow-resized 2×4/4×4 (`< 240dp`) fallback, actual formatted-string `TextPaint` measurement, and `☀\uFE0E` presentation selector.
2. **`docs/design/round8-v019.md` (§1.7)**:
   - Added explicit "cents are never dropped", spare-width sparkline expansion, and the L6-stacked overflow fallback trigger.
3. **`docs/design/widgets.md` (§3.6)**:
   - Added Round 8b mockups to the §3.6 header and marked §3.6.1 as superseded by round 8b.
   - Fixed the §3.6.3 heading/blockquote contradiction (clarifying the table *is* the round 8b ladder with full-precision L6 + overflow fallback).
   - Fixed out-of-order section numbering (`3.6.6` appeared before `3.6.5` → renumbered `3.6.5` Round 8b column, `3.6.6` Supersessions) and added `§4 W1: < 155dp` hidden sparkline to the supersessions list.
4. **`docs/design/README.md`**:
   - Updated the `round8b-widget-columns.md` index row (line 31) and Round 8 item 12 summary (line 193) to remove stale `20dp` floor, `compact session price`, and `L0–L4` references.
5. **`docs/design/mockups/widget-2x2-cover-sparkline-overnight-dark.html` & `png/widget-2x2-cover-sparkline-overnight-dark.png`**:
   - Replaced compact whole-dollar `668` / `517` with approved full-precision L6 (`668.42` / `517.10`, `sym 9`, `sess 8`, `price 9.5`, `cap 31×14 @ 7.5`, `spark 20×14`) and re-rendered the `@2x` PNG (`233 KB`).
