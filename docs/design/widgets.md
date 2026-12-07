# Home-Screen Widgets & Samsung One UI Specification — `market_viewer`

Complete visual, sizing, responsive-breakpoint, Samsung One UI (Galaxy Z Fold), and scrolling architecture specification for `info.zhuoyin.marketviewer` widgets. All color, typography, and sparkline tokens inherit from [tokens.md](tokens.md) and [tokens.json](tokens.json).

All app Settings—**Theme (`Light / Dark / System`)**, **Invert Gain/Loss Colors**, **Refresh Interval**, and **Watchlist Order** (persisted as an ordered list of symbols in DataStore)—apply synchronously to all widget instances. All widget dates and timestamps **MUST** format strictly in **`en-US` (`Locale.US`)** and **`America/New_York` (`EST`/`EDT`)** — never `Locale.getDefault()` / system locale (see [tokens.md](tokens.md) §2.1 & [sessions.md](sessions.md) §7).

> **v0.1.5 Denser Rows Note**: Based on Galaxy Z Fold 8 One UI device testing (v0.1.4), vertical row heights and outer container padding were tightened ~20–28% across all three widget sizes (`2×2`: `42–46dp → 33–35dp`, `2×4`: `42.5–48dp → 33–35dp`, `4×4`: `46.5–49dp → 37dp`; `32dp` compact floor on `H1 < 152dp`).
>
> **v0.1.6 Fold-8 Polish Supersession (`2×2` / `2×4` Compact + Whole-Row + Corner-Safe)**: Retesting v0.1.5 on physical Galaxy Z Fold 8 (One UI `24–28dp+` rounded corners) refined `2×2` and `2×4` further: (1) **drop the per-row Overnight second line and inline row moon glyph** on `2×2` and `2×4` (**Option A**; `4×4` **keeps** the per-row Overnight line); (2) compute exact **whole-row** `rowHeightDp` (`32–40dp`) and `maxVisibleFullRows` dynamically from available widget height so the last row is **never cut in half** (peek allowed only if `>= 12dp` + scroll pill); (3) derive `2×2` horizontal and vertical insets from `@android:dimen/system_app_widget_background_radius` (API 31+, `24dp` fallback) and pull ticker + sparkline closer inward (`4dp` gap, `28×16dp` sparkline, `13dp` horizontal / `8dp` vertical inset at `R = 28dp`) so One UI corners never clip text; and (4) confirm single-line ellipsis (`maxLines = 1`, `ellipsize = end`) for long company names. See **§3.5** below for exact formulas and Codex handoff.

---

## 1. Widget Family Overview & Naming Convention

Three home-screen widget providers are exposed in the Android widget picker, modeled directly on the **iOS Stocks** widget family (Small, Medium, Large) with **vertical list scrolling** across the full watchlist:

| Widget Name | Picker Footprint (`W × H`) | iOS Stocks Equivalent | Reference Canvas (`dp`) | Adaptive Row Height (`dp`) | Visible Rows — Ref / Fold `5×6` Min | Mockups |
|---|---|---|---|---|---|---|
| **2×2 (Small)** | `2 cols × 2 rows` | iOS Small Watchlist | `168 × 162 dp` *(Fold cover min `132 × 140 dp`)* | **`32–40dp`** whole-row (`32.0–32.5dp` Ov · `36.0–36.5dp` Reg on `162dp`) | **4 whole** *(Ref)* · **3 whole** *(Fold `5×6`)* | [widget-2x2-compact-dark.html](mockups/widget-2x2-compact-dark.html) · [widget-2x2-compact-light.html](mockups/widget-2x2-compact-light.html) · [widget-2x2-corners-dark.html](mockups/widget-2x2-corners-dark.html) · [widget-2x2-corners-light.html](mockups/widget-2x2-corners-light.html) · [widget-2x2-dark.html](mockups/widget-2x2-dark.html) · [widget-2x2-light.html](mockups/widget-2x2-light.html) |
| **2×4 (Medium)** | `4 cols × 2 rows` *(2 rows tall × 4 cols wide)* | iOS Medium Watchlist | `336 × 162 dp` *(Fold cover min `268 × 140 dp`)* | **`32–40dp`** whole-row (`32.0–32.5dp` Ov · `36.0–36.5dp` Reg on `162dp`) | **4 whole** *(Ref)* · **3 whole** *(Fold `5×6`)* | [widget-2x4-compact-dark.html](mockups/widget-2x4-compact-dark.html) · [widget-2x4-compact-light.html](mockups/widget-2x4-compact-light.html) · [widget-2x4-dark.html](mockups/widget-2x4-dark.html) · [widget-2x4-light.html](mockups/widget-2x4-light.html) |
| **4×4 (Large)** | `4 cols × 4 rows` | iOS Large Watchlist | `336 × 346 dp` *(Fold cover min `268 × 292 dp`)* | **`37–39dp`** *(keeps per-row Overnight line)* | **7+peek / 8 whole** *(Ref)* · **6 whole** *(Fold `5×6`)* | [widget-4x4-overnight-dark.html](mockups/widget-4x4-overnight-dark.html) · [widget-4x4-overnight-light.html](mockups/widget-4x4-overnight-light.html) · [widget-4x4-dark.html](mockups/widget-4x4-dark.html) · [widget-4x4-light.html](mockups/widget-4x4-light.html) |

> **Orientation note on "2×4"**: In iOS widget terminology, "2×4" denotes **2 rows high × 4 columns wide** (`targetCellWidth="4"`, `targetCellHeight="2"`). Because all three providers support `resizeMode="horizontal|vertical"`, if a user also resizes a `2×2` widget vertically into a tall `2 cols × 4 rows` strip, the responsive breakpoint matrix below seamlessly renders **6–7 compact rows** with zero clipping.

---

## 2. Shared Widget Container & Chrome

- **Background**: `color.widget.bg` (`#1C1C1E` Dark / `#FFFFFF` Light).
- **Corner Radius**: `22dp` (`radius.widget`) with `android:clipToOutline="true"` on API 21+ (and `@android:dimen/system_app_widget_background_radius` alignment on Android 12+ so One UI and Pixel launchers apply matching concentric rounding).
- **Inner Border**: `0.5dp` hairline (`color.widget.border`: `rgba(255,255,255,0.08)` Dark / `rgba(0,0,0,0.06)` Light) keeps dark cards legible against dark wallpapers and white cards crisp against light wallpapers.
- **Hairline Row Dividers**: `0.5dp` `color.divider.hairline` (`#262628` Dark / `#E5E5EA` Light), inset `12dp` on left and right (`paddingHorizontal`).
- **Tap Actions**:
  - Tapping any ticker row launches `MainActivity` (bringing the Stock List to the foreground).
  - Tapping the refresh icon (`↻`, in the `4×4` header, the `2×4` fixed bottom bar, or the scrollable list's bottom `"Updated Sun 10:48 PM · Refresh"` / `"Sun 10:48 PM ↻"` footer row) dispatches `ACTION_MANUAL_REFRESH` to update quotes immediately—essential when Refresh Interval is set to `Manual only`.
- **Unavailable Quote (`SPCX`)**: Renders cleanly in every widget size with symbol `SPCX`, muted dashed sparkline (when sparkline column is shown), `"—"` price, and neutral gray capsule (`N/A` in `2×4`/`4×4`, `—` in `2×2`).

---

## 3. Detailed Widget Layouts & Exact Row Math (v0.1.5 Denser Rows)

### 3.1 `2×2` Widget (Small)
> **v0.1.6 Update**: For corner-safe padding (`hInset = 12–15dp`, `vInset = 7–10dp`), tightened `4dp` ticker↔sparkline gap + `28×16dp` sparkline, Option A overnight drop, and exact whole-row height (`32–40dp`), follow **§3.5** below.
- **Container Padding**: `10dp` horizontal, `6dp` top, `5dp` bottom (`11dp` vertical; tightens to `9dp` horizontal, `5dp` top/bottom = `10dp` vertical on `W1 < 155dp` / `H1 < 152dp`).
- **Header**: **Omitted** to preserve maximum row density (matches iOS Stocks Small widget). During Regular hours, a compact `24dp` scrollable footer item (`"Sun 10:48 PM ↻"`, always `EEE h:mm a` in `Locale.US`) sits below the last ticker. During extended/closed sessions, a fixed `15.5dp` bottom caption bar (`15dp` + `0.5dp` top rule + `1dp` top margin = `16.5dp` overhead) stays pinned at the bottom.
- **Row Height & Visible Count** (`+ 0.5dp` hairline divider between rows):
  - **Standard Regular (`H2 >= 152dp`, ref `162dp`, `151dp` usable)**: **`35dp` row height** → `4 × 35 + 1.5 = 141.5dp <= 151dp` (**4 full rows visible**: `VOO, QQQ, IBKR, NVDA`, scrolling reveals all 11 tickers). Also fits **4 full rows** on Fold Inner Landscape (`156dp` → `145dp` usable).
  - **Standard Overnight/Extended (`H2 >= 152dp`, ref `162dp`, `134.5dp` usable)**: **`33dp` row height** → `4 × 33 + 1.5 = 133.5dp <= 134.5dp` (**4 full rows visible**: `VOO, QQQ, IBKR, NVDA`, cleanly flush above the fixed bottom caption bar).
  - **Compact Fold Cover `5×6` (`H1 < 152dp`, `140dp` height)**: **`32dp` row height** → Regular (`130dp` usable): `4 × 32 + 1.5 = 129.5dp` (**4 full rows**); Overnight (`113.5dp` usable): `3 × 32 + 1.0 = 97dp` (**3 full rows + `16.5dp` scroll peek of row 4**, preserving the 3-row minimum with zero clipping).
- **Row Anatomy (Content Height: `26.5dp` left / `29.5dp` right → zero vertical clip inside `32–35dp`)**:
  - **Tier S-Standard (`W2: 155dp <= width < 240dp`, e.g. `168dp`)**:
    - Inner width: `168 - 20 = 148dp`.
    - Left (`weight(1f)` ~ `58dp`): Ticker (`12.5sp Bold`, `LH 14dp`) + `1dp` gap + short truncated company (`9.5sp Regular`, `LH 11.5dp`, `text.secondary`).
    - Middle (`30dp × 17dp`, `5dp` gaps): Mini intraday sparkline (`1.2dp` stroke + vertical gradient; dotted baseline omitted at `30dp` width).
    - Right (`48dp`, right-aligned): Price (`11.5sp SemiBold`, `LH 13dp`, `tnum`) + `1.5dp` gap + compact filled capsule (`46dp × 15dp`, `radius = 4dp`, `9.5sp SemiBold`, `-1.49%`).
  - **Tier S-Narrow (`W1: width < 155dp`, e.g. Fold cover `5×6` at `132dp`)**:
    - Inner width: `132 - 18 = 114dp`.
    - **Sparkline hidden** to guarantee legibility and prevent text collision.
    - Left (`weight(1f)` ~ `60dp`): Ticker (`12.5sp Bold`, `LH 14dp`) + truncated company (`9.5sp Regular`, `LH 11.5dp`).
    - Right (`50dp`, right-aligned): Price (`11.5sp SemiBold`, `LH 13dp`, `tnum`) + `1.5dp` gap + compact filled capsule (`48dp × 15dp`, `radius = 4dp`, `9.5sp SemiBold`, `-1.49%`).

### 3.2 `2×4` Widget (Medium: `4 cols × 2 rows`)
> **v0.1.6 Update**: Per-row extended/overnight line 2 is **dropped (Option A)** in favor of single-line ellipsized Company Name, and row height/padding uses the exact whole-row formula (`32–40dp`) in **§3.5** below.
- **Container Padding**: `12dp` horizontal, `6dp` top, `5dp` bottom (`11dp` vertical; tightens to `10dp` horizontal, `5dp` top/bottom = `10dp` vertical on `W3 < 290dp` / `H1 < 152dp`).
- **Header**: **Omitted** (matches iOS Stocks Medium widget). During Regular hours, a scrollable bottom footer (`26dp`) shows `"Updated Mon 2:15 PM · Tap to refresh ↻"` (strictly `EEE h:mm a` in `Locale.US`). During extended/closed sessions, a fixed `15.5dp` bottom caption bar (`+ 1dp` top margin = `16.5dp` overhead) stays pinned at the bottom.
- **Row Height & Visible Count** (`+ 0.5dp` hairline divider between rows):
  - **Standard Regular (`H2 >= 152dp`, ref `162dp`, `151dp` usable)**: **`35dp` row height** → `4 × 35 + 1.5 = 141.5dp <= 151dp` (**4 full rows visible**: `VOO, QQQ, IBKR, NVDA`, zero clip; also fits **4 full rows** on Fold Inner Landscape `156dp`).
  - **Standard Overnight/Extended (`H2 >= 152dp`, ref `162dp`, `134.5dp` usable)**: **`33dp` row height** → `4 × 33 + 1.5 = 133.5dp <= 134.5dp` (**4 full rows visible**: `VOO, QQQ, IBKR, NVDA`, flush above the fixed caption bar).
  - **Compact Fold Cover `5×6` (`H1 < 152dp`, `140dp` height)**: **`32dp` row height** → Regular (`130dp` usable): `4 × 32 + 1.5 = 129.5dp` (**4 full rows**); Overnight (`113.5dp` usable): `3 × 32 + 1.0 = 97dp` (**3 full rows + `16.5dp` scroll peek of row 4**, zero clipping).
- **Row Anatomy (Reference `336dp`, inner width `312dp`; Content Height: `28dp` left / `30.5dp` right → zero vertical clip inside `32–35dp`)**:
  - **Left (`weight(1f)`, `~168dp`)**: Ticker (`13.5sp Bold`, `LH 15dp`) + `1dp` gap + Company Name (`10.5sp Regular`, `LH 12.5dp`, `text.secondary`, single-line ellipsis) or extended sub-line (`9.5sp SemiBold tnum`, `LH 12dp`).
  - **Middle (`56dp × 20dp`, `8dp` gaps)**: Full intraday sparkline (`1.3dp` stroke, gradient fill `0.24 -> 0.00`, dotted `0.9dp` previous-close baseline when in range). Narrowed to `48dp × 18dp` when `W3 < 290dp`.
  - **Right (`68dp`, right-aligned)**: Price (`12.5sp SemiBold`, `LH 13.5dp`, `tnum`) + `1.5dp` gap + filled percent capsule (`60dp × 15.5dp`, `radius = 4.5dp`, `10sp SemiBold`, `tnum`, white text).

### 3.3 `4×4` Widget (Large: `4 cols × 4 rows`)
- **Container Padding**: `12dp` horizontal, `7dp` top, `6dp` bottom (`13dp` vertical; tightens to `10dp` horizontal, `6dp` top, `5dp` bottom = `11dp` vertical on `H3-Compact < 325dp` / `W3 < 290dp`).
- **Compact Header (`height = 25dp` + `0.5dp` divider + `2dp` bottom margin = `27.5dp`)**:
  - Left: `"Stocks"` (`14.5sp Bold`, `color.text.primary`) + **trade date** (`"Dec 7"` during active `OVERNIGHT` / `PRE_MARKET` / `REGULAR` / `AFTER_HOURS` / `PAUSED`; local calendar date during `WEEKEND` / `HOLIDAY` — `14.5sp SemiBold`, `color.text.secondary`, `5dp` gap, strictly `Locale.US`). Never show the prior evening's calendar date (`"Dec 6"`) while `Overnight` is live for `Dec 7`.
  - Right: Active session pill (`[☾ Overnight]` / `[☀ Pre-Market]` / `[◐ After Hours]` `height = 16dp`, `9.5sp` SemiBold on `W4 >= 290dp`, icon-only `[☾]` on `W3 240–289dp`; `Paused` amber or `Closed` neutral tag when closed; hidden during normal `REGULAR`) + **weekday-qualified wall-clock timestamp** (`"Sun 10:48 PM"`, `10sp` Medium, `tnum`, `color.text.secondary`, strictly `EEE h:mm a` in `Locale.US`) + tap-to-refresh icon (`↻`, `12dp` icon inside `32dp` tap box).
- **Row Height & Visible Count (Unified **`37dp`** across both Regular and Overnight!)**:
  - **Reference (`336 × 346 dp`)**:
    - Regular (`346 - 13 - 27.5 = 305.5dp` usable): `8 × 37 + 3.5 = 299.5dp` → **`8` full rows visible** (`VOO, QQQ, IBKR, NVDA, SPCX, AMD, AAPL, GOOG`), scrolling through `AMZN, META, TSLA`.
    - Overnight (`346 - 13 - 27.5 - 16.5 = 289dp` usable): `7 × 37 + 3.0 = 262dp` → **`7` full rows visible** (`VOO, QQQ, IBKR, NVDA, SPCX, AMD, AAPL`) + subtle `27dp` scroll-affordance peek of row 8 (`GOOG`).
  - **Tight Fold Cover `5×6` (`268 × 292 dp`, `11dp` pad)**:
    - Regular (`253.5dp` usable): `6 × 37 + 2.5 = 224.5dp` → **`6` full rows** (+ `29dp` peek).
    - Overnight (`237dp` usable): `6 × 37 + 2.5 = 224.5dp` → **`6` full rows** (meets the 6-row minimum even on the tightest Fold Cover `5×6` grid!).
  - **Fold Cover `4×5` (`312 × 368 dp`)**: **`8` full rows** (both Regular `327.5dp` & Overnight `311dp` usable).
  - **Fold Inner Portrait (`344 × 408 dp`)**: **`9` full rows** (both Regular `367.5dp` & Overnight `351dp` usable).
  - **Fold Inner Landscape (`396 × 320 dp`, `11dp` pad)**: **`7` full rows** (both Regular `281.5dp` & Overnight `265dp` usable).
- **Row Anatomy (`37dp`, Content Height: `28.5dp` left / `31.5dp` right → `3–4dp` vertical breathing room per row)**:
  - Identical crisp 3-column layout to `2×4` (`13.5sp` Ticker `LH 15dp`, `10.5sp` Company `LH 12.5dp` or `9.5sp` Extended line `LH 12dp`, `58×21dp` Sparkline with dotted baseline [`50×19dp` on `W3`], `12.5sp` Price `LH 14dp`, `60×16dp` Percent Capsule `10sp` SemiBold `r=4.5dp`).

---

## 3.4 US 23/5 Overnight, Pre-Market & After-Hours Widget Behavior (Round 3b / 3c Decisions)

### Decisions & Justification
- **Unambiguous Trade Date vs. Wall-Clock Time (`4×4` & `2×4`)**: Every widget clock timestamp includes its **calendar weekday (`EEE h:mm a`, e.g. `Sun 10:48 PM`)** in `Locale.US`, paired with an explicit trading-day qualifier (`☾ Mon Dec 7 trading day` on `4×4` footer; `☾ Mon Dec 7 day` on `2×4` footer) so `Dec 7` + `10:48 PM` can never be misread as Monday evening.
- **Unified Regular-Close Label (`Close · Fri Dec 4`) Across All Sizes**:
  - **`4×4`, `2×4`, and standard `2×2` (`W2 >= 155dp`)** all use the exact same unified label: **`Close · <EEE MMM d>`** (e.g., **`Close · Fri Dec 4`**) — replacing legacy mismatched `"Close: Fri Dec 4"`, `"Fri close"`, and `"Close · Dec 4"`.
  - **Ultra-narrow `2×2` Fold Cover (`W1 < 155dp`, e.g. `132dp` / `112dp` inner width)**: Documented shortest fallback drops `"Close · "` while preserving the full weekday + month + day: **`Fri Dec 4`** (`☾ Night` | `Fri Dec 4`). **`"Close · Fri 4"` is FORBIDDEN**, and dropping the weekday to `"Close · Dec 4"` is **FORBIDDEN** unless the weekday is already stated on the same line.
- **Regular `%` Capsule + Explicit Extended-Hours Readout**: Primary price, `%` capsule, and `1D` sparkline stay locked to the **official regular session** across all three widget sizes. Starting in **v0.1.6**, **`4×4` KEEPS** the live extended price & `%` sub-line inside each active row (`☾ Overnight 138.07 -0.53%`), while compact **`2×2` and `2×4` DROP** the per-row extended sub-line and per-row moon glyph (**Option A**, see §3.5) so tickers stay clean, uncramped, and corner-safe, relying on the always-visible fixed bottom caption bar (`☾ Overnight | Close · Fri Dec 4` on `2×2`; `☾ Mon Dec 7 day · Close · Fri Dec 4 | Sun 10:48 PM ↻` on `2×4`) for session honesty.
- **Mandatory `en-US` Locale**: All widget dates (`Dec 7`, `Close · Fri Dec 4`, `Fri Dec 4`) and times (`Sun 10:48 PM`) must format with `Locale.US`, never the device system locale.

### Per-Size Specification (Active Overnight / Pre-Market / After Hours — v0.1.6 Fold-8 Polish)

| Widget Size | Top Header | Visible Rows & Row Height | Row Line 2 (Active Extended Quote) | Row Line 2 (No Extended Quote, e.g. `IBKR`/`SPCX`) | Fixed Bottom Caption Bar (`0.5dp` top rule, always visible during extended sessions) |
|---|---|---|---|---|---|
| **`4×4` Large** (`336×346dp`) | `Stocks  Dec 7` + `[☾ Overnight]` (`[☾]` on `W3`) + **`Sun 10:48 PM ↻`** (`25dp`) | **7+peek** (`37dp` Ref) · **6–9 whole** (`37–39dp` adaptive; see §3.5) | **`☾ Overnight 138.07 -0.53%`** (`9.5sp` SemiBold `tnum`; `☾ Night` on `W3 < 290dp`; `☀ Pre` / `◐ Post` for pre/post) — **KEPT on `4×4`** | Normal Company Name (`10.5sp` Regular, 1-line ellipsis) | `height = 16dp`: Left **`Close · Fri Dec 4`** (`9sp` Medium `text.secondary`) · Right **`☾ Mon Dec 7 trading day`** (`9sp` SemiBold indigo; `W3`: `☾ Mon Dec 7 day`) |
| **`2×4` Medium** (`336×162dp`) | *(Omitted — matches iOS Medium)* | **4 whole** (`32–32.5dp` Ref) · **3–5 whole** (`32–40dp` adaptive; see §3.5) | **Dropped (Option A)** → Normal Company Name (`10.5sp` Regular, `maxLines = 1`, `ellipsize = end`) | Normal Company Name (`10.5sp` Regular, 1-line ellipsis) | `height = 16dp`: Left **`☾ Mon Dec 7 day · Close · Fri Dec 4`** (`9sp` Medium; `W3`: `☾ Dec 7 day · Close · Fri Dec 4`; After Hours: `◐ Post · Close · Fri Dec 4`) · Right **`Sun 10:48 PM ↻`** (`9sp` Medium `tnum`, tap to refresh) |
| **`2×2` Small** (`168×162dp`) | *(Omitted — matches iOS Small)* | **4 whole** (`32–32.5dp` Ref) · **3–5 whole** (`32–40dp` adaptive; see §3.5) | **Dropped (Option A)** — NO per-row `☾` glyph or overnight sub-line → Ticker (`12.5sp Bold`) over single-line ellipsized Company Name (`9.5sp Regular`) | Ticker over single-line ellipsized Company Name (`9.5sp Regular`) | `height = 16dp` (tooltip-free): Left **`☾ Overnight`** (`8.5sp` SemiBold indigo; falls back to **`☾ Night`** when date is wide e.g. `Wed Sep 30`) · Right **`Close · Fri Dec 4`** (`8.5sp` Medium `text.secondary`). **`W1 < 155dp` shortest fallback**: Left **`☾ Night`** · Right **`Fri Dec 4`** (weekday+month+day preserved). |

> **Closed / Paused / Early-Close Footer Short Forms**: During `PAUSED`, `HOLIDAY`, `WEEKEND_CLOSED`, and `EARLY_CLOSE`, use the exact Round 3c short forms in [sessions.md](sessions.md) §4.2–§4.3 (and `zh-CN` equivalents in [language.md](language.md) §3–§4). During normal `REGULAR` trading hours, omit the fixed bottom caption bar so the whole-row formula (§3.5) allocates the extra `16.5dp` cleanly across whole rows.

---

## 3.5 v0.1.6 Fold-8 Polish — Compact `2×2` / `2×4`, Whole-Row Formula, Ellipsis & Corner-Safe Spacing

Physical Galaxy Z Fold 8 retesting of v0.1.5 exposed three home-screen widget polish issues: (a) cramped `2×4` rows where the per-row `☾ Overnight 668.08 -0.19%` line crowded the bottom caption bar; (b) `2×2` / `2×4` heights cutting the last visible row in half; and (c) Samsung One UI's large `24–28dp+` rounded corners nearly clipping the left ticker and right price on `2×2` top/bottom rows.

### 3.5.1 Compact `2×2` / `2×4` — Drop Per-Row Overnight Line (**Option A Selected**)

- **Decision — Option A (Selected Default)**: On **`2×2`** and **`2×4`**, **remove the per-row Overnight / Pre / Post second line (`"☾ Overnight 667.57 -0.27%"`) AND remove the per-row inline `☾` glyph completely**. Every row displays strictly **Ticker + single-line ellipsized Company Name** (left), **Sparkline** (middle, when `W >= 155dp`), and **Regular Price + Regular `%` Capsule** (right). **`4×4` KEEPS** the per-row extended line for full dashboard richness (contrast mockups: [widget-4x4-overnight-dark.html](mockups/widget-4x4-overnight-dark.html) · [widget-4x4-overnight-light.html](mockups/widget-4x4-overnight-light.html)).
- **Why Option A beats Option B** *(inline `☾` glyph next to ticker or capsule, no second line)*:
  1. Reclaims **`14 dp`** of horizontal width in the `2×2` ticker column (`10dp` icon + `4dp` margin), directly enabling corner-safe inward spacing without cramping 4–5 character symbols (`NVDA`, `GOOGL`, `BRK-B`).
  2. Eliminates 4–6 identical stacked moons repeating down a tiny card while the **fixed `16dp` bottom session caption bar** (`☾ Overnight | Close · Fri Dec 4` on `2×2`; `☾ Mon Dec 7 day · Close · Fri Dec 4 | Sun 10:48 PM ↻` on `2×4`) already states the active session and regular-close basis honestly at the widget level.
  3. Gives `2×2` and `2×4` identical, uncluttered typography rhythm across Regular and Overnight hours (`26–30.5dp` content height inside `32–40dp` rows).
- **Compact Mockups**: [widget-2x2-compact-dark.html](mockups/widget-2x2-compact-dark.html) · [widget-2x2-compact-light.html](mockups/widget-2x2-compact-light.html) · [widget-2x4-compact-dark.html](mockups/widget-2x4-compact-dark.html) · [widget-2x4-compact-light.html](mockups/widget-2x4-compact-light.html).

### 3.5.2 Single-Line Company Name Ellipsis Policy (`2×2` and `2×4`)

- **Decision**: Long company names (e.g., `"Space Exploration Technologies"` → `"Space Exploration Tec…"` / `"Space Explor…"`, `"Interactive Brokers Group, Inc."` → `"Interactive Br…"`) **MUST use single-line end ellipsis** (`android:maxLines="1"`, `android:ellipsize="end"`, `layout_width="0dp"` / `match_parent` inside `weight(1f)` column).
- **Never wrap company names to 2 lines** in any widget size (`2×2`, `2×4`, or `4×4`). Wrapping breaks the deterministic whole-row pitch (`32–40dp`), causes uneven row heights, and re-introduces bottom-row clipping.

### 3.5.3 `2×2` Corner-Safe Spacing & Horizontal Column Geometry (`R = 28dp` One UI Proof)

Mockups with `28dp` corner radius overlay: [widget-2x2-corners-dark.html](mockups/widget-2x2-corners-dark.html) · [widget-2x2-corners-light.html](mockups/widget-2x2-corners-light.html).

1. **Corner Radius Resolution (`cornerRadiusDp`)**:
   - **API 31+ (Android 12+)**: Read `@android:dimen/system_app_widget_background_radius` in `dp` (`resources.getDimension(android.R.dimen.system_app_widget_background_radius) / density`), clamped to **`[16f, 32f]`** (apply the same system radius to `widget_dark.xml` / `widget_light.xml` via `res/values-v31/`). On Samsung One UI (Z Fold 8), this resolves to **`24–28dp`**; on Pixel Launcher, **`22–28dp`**.
   - **Fallback (API < 31 or unresolved `<= 0`)**: **`24f` dp** for safe-inset math (`22dp` drawable corner radius on API < 31).
2. **Corner-Derived Container Insets (`hInsetDp` & `baseVerticalInsetDp`)**:
   - **`2×2` Horizontal Inset (`hInsetDp`)**:
     - `W2 >= 155dp`: **`clamp(round(0.46f * R), 12, 15)`** → **`13dp`** at One UI `R = 28dp` (`12dp` at `R <= 24dp` fallback, `15dp` at `R = 32dp`).
     - `W1 < 155dp` (Fold Cover `5×6`, `132dp`): **`clamp(round(0.42f * R), 11, 13)`** → **`12dp`** at `R = 28dp` (`11dp` at `R <= 24dp`).
   - **`2×4` & `4×4` Horizontal Inset**: `W4 >= 290dp`: `clamp(round(0.46f * R), 12, 15)` (`13dp` at `R = 28dp`, `12dp` fallback); `W3 < 290dp`: `clamp(round(0.42f * R), 11, 13)` (`12dp` at `R = 28dp`, `11dp` fallback).
   - **Top & Bottom Base Inset (`baseVerticalInsetDp`, rows next to corners)**:
     - **`clamp(round(0.29f * R), 7, 10)`** → **`8dp`** at One UI `R = 28dp` (`7dp` at `R <= 24dp` fallback; `9dp` at `R = 32dp`). On `4×4` compact `H < 325dp`, cap at `7dp` when `R <= 28dp` (`8dp` only if `R > 28dp`).
   - **Geometric Clearance Proof at `R = 28dp` (One UI worst case)**:
     - Container safe box corner sits at `(hInset, vInset) = (13dp, 8dp)`. Distance from the `28dp` quarter-circle center `(28, 28)` is $\sqrt{(28-13)^2 + (28-8)^2} = \sqrt{225 + 400} = 25.00\text{ dp} < 28.00\text{ dp}$ → **`3.0 dp` radial clearance** at the container box and **`~5.0 dp` clearance** from actual top-row glyph cap-height (`y = 10.5dp`) and bottom caption baseline (`y = 11.5dp`)!
     - On tightest `W1` (`132 × 140 dp`) at `(12dp, 8dp)`: $\sqrt{16^2 + 20^2} = 25.61\text{ dp} < 28\text{ dp}$ → **`2.4 dp`** box clearance (`~4.5dp` ink clearance). Zero corner clipping on any row!
3. **Inward-Pulled `2×2` Horizontal Column Budget (`168dp` Ref at `R = 28dp`, `142dp` inner width)**:

| Column / Gap | `W2: 155–239dp` (`168dp` Ref, `R = 28dp`) | `W1: < 155dp` (`132dp` Cover `5×6`, `R = 28dp`) | Notes |
|---|---|---|---|
| **Left / Right Inset (`hInsetDp`)** | **`13dp`** each (`12dp` at `R <= 24dp`) | **`12dp`** each (`11dp` at `R <= 24dp`) | Derived from `system_app_widget_background_radius` |
| **Ticker + Company Column** | **`weight(1f)`** (`56dp` on `168dp`; `43dp` min at `155dp`) | **`weight(1f)`** (`54dp` on `132dp`) | No `☾` icon; 1-line ellipsis on company (`9.5sp`) |
| **Ticker ↔ Sparkline Gap** | **`4dp`** *(tightened from `6dp`)* | *(sparkline hidden)* | Pulls ticker + sparkline inward together |
| **Sparkline (`W × H`)** | **`28 × 16 dp`** *(trimmed from `30 × 17 dp`)* | Hidden (`0dp`) | `1.2dp` stroke, gradient fill, no baseline |
| **Sparkline ↔ Price Gap** | **`6dp`** | **`6dp`** *(Ticker ↔ Price)* | Keeps sparkline tail clear of right-aligned digits |
| **Price + Capsule Column** | **`48dp`** (`46 × 15 dp` capsule, `r = 4dp`) | **`48dp`** (`48 × 15 dp` capsule, `r = 4dp`) | Price `11.5sp` SemiBold `tnum` (`maxWidth = 48dp`); capsule `9.5sp` |
| **Total Width Sum** | `13 + 56 + 4 + 28 + 6 + 48 + 13 = 168dp` | `12 + 54 + 6 + 48 + 12 = 132dp` | Zero overflow; `3–5dp` corner clearance |

### 3.5.4 Exact Whole-Row Formula (`rowHeightDp` + `maxVisibleFullRows`) & Scroll Pill Rule

To guarantee `2×2` and `2×4` **never cut the last visible row in half**, compute `maxVisibleFullRows`, `rowHeightDp`, and pixel-exact `topPadPx`/`bottomPadPx` dynamically inside `Cell` from the launcher's actual `(width, height)` and `cornerRadiusDp`:

```kotlin
data class RowLayoutSpec(
    val maxVisibleFullRows: Int,
    val rowHeightDp: Float,      // exact row height (excluding 0.5dp hairline divider)
    val topPadDp: Float,         // baseVerticalInsetDp + absorbed extra top padding
    val bottomPadDp: Float,      // baseVerticalInsetDp + absorbed extra bottom padding
    val hasIntentionalPeek: Boolean, // true ONLY when peekDp >= 12f
)

fun computeRowLayout(
    size: WidgetSize,
    heightDp: Int,
    cornerRadiusDp: Float, // API 31+ system_app_widget_background_radius clamped [16f, 32f], fallback 24f
    extended: Boolean,     // true when fixed bottom caption bar (16.5dp) is shown
): RowLayoutSpec {
    val dividerDp = 0.5f
    val headerDp = if (size == WidgetSize.Large) 27.5f else 0f
    val footerDp = if (extended) 16.5f else 0f
    val baseV = when {
        size == WidgetSize.Large && heightDp < 325 ->
            (cornerRadiusDp * 0.29f).roundToInt().coerceIn(7, 8).coerceAtMost(if (cornerRadiusDp <= 28f) 7 else 8).toFloat()
        else -> (cornerRadiusDp * 0.29f).roundToInt().coerceIn(7, 10).toFloat()
    }
    val availableDp = (heightDp - 2f * baseV - headerDp - footerDp).coerceAtLeast(32f)

    val minRowDp = if (size == WidgetSize.Large) 37.0f else 32.0f
    val maxWholeRowDp = if (size == WidgetSize.Large) 39.0f else 40.0f
    val minPeekDp = 12.0f

    val maxVisibleFullRows = floor((availableDp + dividerDp) / (minRowDp + dividerDp))
        .toInt().coerceAtLeast(1)

    // For 4x4, preserve intentional >= 12dp peek at 37dp when space clearly exceeds maxWholeRowDp;
    // for 2x2 / 2x4, always prefer ending on an exact whole row inside [32dp, 40dp].
    val exactRowDp = (availableDp - (maxVisibleFullRows - 1) * dividerDp) / maxVisibleFullRows
    if (exactRowDp <= maxWholeRowDp) {
        val snappedRowDp = floor(exactRowDp * 2f) / 2f // 0.5dp steps; never overflows availableDp
        val usedDp = maxVisibleFullRows * snappedRowDp + (maxVisibleFullRows - 1) * dividerDp
        val extraDp = (availableDp - usedDp).coerceAtLeast(0f)
        return RowLayoutSpec(
            maxVisibleFullRows = maxVisibleFullRows,
            rowHeightDp = snappedRowDp,
            topPadDp = baseV + floor(extraDp / 2f),
            bottomPadDp = baseV + ceil(extraDp / 2f),
            hasIntentionalPeek = false,
        )
    }

    // Even at maxWholeRowDp, leftover space remains (e.g., 4x4 with >=12dp peek, or ultra-short resized 2x2):
    val cappedRowDp = if (size == WidgetSize.Large) minRowDp else maxWholeRowDp
    val usedDp = maxVisibleFullRows * cappedRowDp + (maxVisibleFullRows - 1) * dividerDp
    val remDp = (availableDp - usedDp).coerceAtLeast(0f)
    return if (remDp >= minPeekDp) {
        RowLayoutSpec(maxVisibleFullRows, cappedRowDp, baseV, baseV, hasIntentionalPeek = true)
    } else {
        // Absorb any < 12dp sliver into top/bottom padding so no awkward half-cut row ever renders!
        RowLayoutSpec(
            maxVisibleFullRows = maxVisibleFullRows,
            rowHeightDp = cappedRowDp,
            topPadDp = baseV + floor(remDp / 2f),
            bottomPadDp = baseV + ceil(remDp / 2f),
            hasIntentionalPeek = false,
        )
    }
}
```

- **Pixel-Exact `ListView` Alignment Note for Codex**: In `StockWidget.frame()`, convert `topPadDp` / `bottomPadDp` to pixels so `listHeightPx = heightPx - topPx - bottomPx - headerPx - footerPx` equals `maxVisibleFullRows * pitchPx - dividerPx` when `!hasIntentionalPeek` (put any `1–2 px` rounding remainder into `topPx` / `bottomPx`). That ensures Row `maxVisibleFullRows` starts strictly below `listHeightPx` (`0 px` accidental bleed on every DPI).
- **Scroll Pill (`short_indicator` / `tall_indicator`) — STAYS**:
  - **Visibility**: Show whenever `state.tickers.size > layout.maxVisibleFullRows` (essential because ending cleanly on a whole row removes cut-off text as a scroll cue).
  - **Dimensions & Corner-Safe Position**: `2.5dp × 24dp` (`2×2` / `2×4`) or `2.5dp × 44dp` (`4×4`), `radius = 1.25dp`, fill `rgba(255,255,255,0.28)` Dark / `rgba(0,0,0,0.20)` Light, pinned at **`marginEnd = 4dp`** (clears the `13dp` horizontal inset by `6.5dp` so it never touches prices) and **`marginTop = max(topPadDp + 16dp, ceil(cornerRadiusDp))`** (`>= 28dp` on One UI `R = 28dp`, strictly along the straight right edge below the top-right corner arc; `>= 44dp` on `4×4` below the header).

### 3.5.5 Expected Visible Row Counts & Adaptive `rowHeightDp` Across Pixel and Galaxy Z Fold (Overnight vs. Regular)

| Device & Launcher Grid | `2×2` / `2×4` Height (`dp`) | Corner `R` (`dp`) | **`2×2` & `2×4` Overnight** (`rows × rowH`, `vPad`, mode) | **`2×2` & `2×4` Regular** (`rows × rowH`, `vPad`, mode) | **`4×4` Overnight / Regular** (`rows`, `rowH`) |
|---|---|---|---|---|---|
| **Pixel Phone (`4×5` / `5×5` Ref)** | `162` *(typ. `162–176`)* | `24` | **`4` whole** × `32.5dp` (`v = 7dp`, 0 peek) · *(at `170dp`: `4 × 34.5dp`)* | **`4` whole** × `36.5dp` (`v = 7.2dp`, 0 peek) · *(at `176dp`: `5 × 32.0dp`)* | **`7`+26dp peek** (`37dp`) / **`8` whole** (`37.5dp`) |
| **One UI Standard Ref (`162dp`)** | `162` | `28` | **`4` whole** × `32.0dp` (`v = 8dp`, 0 peek) | **`4` whole** × `36.0dp` (`v = 8.2dp`, 0 peek) | **`7`+24dp peek** (`37dp`) / **`8` whole** (`37.0dp`) |
| **Z Fold Cover `5×6` (Tightest)** | `140` | `28` | **`3` whole** × `35.5dp` (`v = 8dp`, 0 peek) | **`3` whole** × `40.0dp` (`v = 9.5dp`, 0 peek) | **`6` whole** (`38.0dp`) / **`6`+24dp peek** (`37dp`) |
| **Z Fold Cover `4×5` (Default)** | `180` | `28` | **`4` whole** × `36.5dp` (`v = 8dp`, 0 peek) | **`5` whole** × `32.0dp` (`v = 9.0dp`, 0 peek) | **`8` whole** (`38.0dp`) / **`8`+25dp peek** (`37dp`) |
| **Z Fold Inner Portrait** | `200` | `28` | **`5` whole** × `33.0dp` (`v = 8.2dp`, 0 peek) | **`5` whole** × `36.0dp` (`v = 9.0dp`, 0 peek) | **`9` whole** (`38.0dp`) / **`9`+27.5dp peek** (`37dp`) |
| **Z Fold Inner Landscape** | `156` | `28` | **`3` whole** × `40.0dp` (`v = 9.2dp`, 0 peek) | **`4` whole** × `34.5dp` (`v = 8.2dp`, 0 peek) | **`7` whole** (`37.0dp`, `v=7`) / **`7`+16.5dp peek** (`37dp`) |

*Verified continuously across every integer height `130dp..220dp` for `2×2` and `2×4` (Overnight & Regular): **0 forbidden `< 12dp` slivers** and **0 half-cut rows**.*

---

## 4. Size-Dependent Layout Breakpoints

Widget layouts switch dynamically using `AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH` / `MIN_HEIGHT` (and `OPTION_APPWIDGET_SIZES` on Android 12+ API 31+) inside `onAppWidgetOptionsChanged()`:

| Width Tier (`minWidthDp`) | Layout Columns | Sparkline | Capsule (`W × H`, Font) | Company Name |
|---|---|---|---|---|
| **W1: `< 155dp`** *(Fold cover `5×6` 2×2)* | 2-column (Left + Right, `hInset = 11–12dp`) | Hidden | `48 × 15 dp` (`9.5sp`) | Single-line ellipsis (`9.5sp`) |
| **W2: `155dp – 239dp`** *(Phone & Fold inner 2×2)* | 3-column compact (`hInset = 12–13dp`, `4dp`/`6dp` gaps) | `28 × 16 dp` (no baseline) | `46 × 15 dp` (`9.5sp`, `48dp` col) | Single-line ellipsis (`9.5sp`) |
| **W3: `240dp – 289dp`** *(Fold cover `5×6` 2×4 & 4×4)* | 3-column medium | `48 × 18 dp` (`2×4`) / `50 × 19 dp` (`4×4`, baseline) | `56 × 15.5 dp` (`10sp`) | Truncated (`10.5sp`) |
| **W4: `>= 290dp`** *(Standard 2×4, 4×4, Fold inner)* | 3-column full | `56 × 20 dp` (`2×4`) / `58 × 21 dp` (`4×4`, baseline) | `60 × 15.5 dp` (`2×4`) / `60 × 16 dp` (`4×4`, `10sp`) | Full width (`10.5sp`, ellipsis) |

| Height Tier (`minHeightDp`) | Top Header | Row Height (Overnight / Regular) | Expected Visible Rows |
|---|---|---|---|
| **H1: `< 152dp`** *(Fold cover `5×6` 2-row)* | Hidden | **`32dp` / `32dp`** | **`3` full + peek** (Overnight) · **`4` full** (Regular) |
| **H2: `152dp – 239dp`** *(Standard & Fold inner 2-row)* | Hidden | **`33dp` / `35dp`** | **`4` full** (Ref & Fold `4×5`) · **`5` full** (Fold inner) · **`3+peek / 4`** (Fold landscape) |
| **H3-Compact: `240dp – 324dp`** *(Fold cover `5×6` & landscape 4×4)* | `25dp` compact `"Stocks Dec 7"` + `↻` (`11dp` v-pad) | **`37dp` / `37dp`** | **`6` full** (`292dp`) · **`7` full** (`320dp`) |
| **H3: `>= 325dp`** *(Standard 4×4, Fold `4×5`, Fold inner)* | `25dp` compact `"Stocks Dec 7"` + `↻` (`13dp` v-pad) | **`37dp` / `37dp`** | **`7`+peek / `8` full** (Ref `346dp`) · **`8` full** (`368dp`) · **`9` full** (`408dp`) |

---

## 5. Samsung One UI & Galaxy Z Fold Sizing Guide

Samsung One UI Launcher differs from stock Pixel Launcher in three ways that cause poorly designed widgets to clip or snap to the wrong grid size:
1. **Tighter horizontal margins & cell aspect ratios** on the narrow Galaxy Z Fold cover screen (`22:9`–`23.1:9`).
2. **Independent Cover vs. Inner screen home grids** (or "Cover screen mirroring" stretching a single layout onto a `~700dp` unfolded display, and rotating to landscape where cells become wide and short).
3. **Aggressive `minWidth`/`minHeight` enforcement** and **Widget Stack** eligibility (One UI refuses to stack or shrinks widgets unexpectedly if `minWidth` exceeds 2 cover-screen cells).

### 5.1 Assumed One UI Cell Size Budgets & Expected Visible Counts (Galaxy Z Fold 5 / 6 / 7 / 8 Class — v0.1.6 Whole-Row)

*Note: Exact pixel dimensions vary slightly by One UI grid setting (`4×5`, `4×6`, `5×6`), Display Zoom, and "Home screen layout" mode. These conservative engineering budgets represent the safe drawable bounding box inside One UI's outer widget padding (`R = 28dp` on One UI, `R = 24dp` on Pixel). Format below: **`Overnight / Regular`** fully-visible rows using the §3.5.4 whole-row formula (`+peek` only when `>= 12dp`).*

| Display & Orientation | One UI Grid | Assumed Cell (`W × H dp`) | `2×2` Bounds & Visible Rows | `2×4` (`4w×2h`) Bounds & Visible Rows | `4×4` Bounds & Visible Rows | Active Breakpoints |
|---|---|---|---|---|---|---|
| **Z Fold Cover (Portrait)** | `4×5` (default) | `74 × 88` | `152 × 180` → **`4 / 5` whole** (`36.5/32.0dp`) | `312 × 180` → **`4 / 5` whole** (`36.5/32.0dp`) | `312 × 368` → **`8 / 8+peek`** (`38/37dp`) | 2×2: `W1/W2+H2` · 2×4: `W4+H2` · 4×4: `W4+H3` |
| **Z Fold Cover (Portrait)** | `5×6` (densest!) | `64 × 68` | `132 × 140` → **`3 / 3` whole** (`35.5/40.0dp`) | `268 × 140` → **`3 / 3` whole** (`35.5/40.0dp`) | `268 × 292` → **`6 / 6+peek`** (`38/37dp`) | 2×2: `W1+H1` · 2×4: `W3+H1` · 4×4: `W3+H3-Compact` |
| **Z Fold Inner (Portrait)** | 2-page `4×5` / `6×5` | `82 × 98` | `168 × 200` → **`5 / 5` whole** (`33.0/36.0dp`) | `344 × 200` → **`5 / 5` whole** (`33.0/36.0dp`) | `344 × 408` → **`9 / 9+peek`** (`38/37dp`) | 2×2: `W2+H2` · 2×4: `W4+H2` · 4×4: `W4+H3` |
| **Z Fold Inner (Landscape)** | 2-page `4×5` / `8×4` | `96 × 76` | `196 × 156` → **`3 / 4` whole** (`40.0/34.5dp`) | `396 × 156` → **`3 / 4` whole** (`40.0/34.5dp`) | `396 × 320` → **`7 / 7+peek`** (`37dp`) | 2×2: `W2+H2` · 2×4: `W4+H2` · 4×4: `W4+H3-Compact` |
| **Pixel / Standard Phone (Ref)** | `4×5` / `5×5` | `80 × 78` | `168 × 162` → **`4 / 4` whole** (`32.5/36.5dp`; `R=28`: `32.0/36.0dp`) | `336 × 162` → **`4 / 4` whole** (`32.5/36.5dp`; `R=28`: `32.0/36.0dp`) | `336 × 346` → **`7+peek / 8`** (`37/37.5dp`) | 2×2: `W2+H2` · 2×4: `W4+H2` · 4×4: `W4+H3` |

### 5.2 Recommended `appwidget-provider` XML Values

Keep `minWidth` and `minHeight` **strictly below the tightest Fold Cover `5×6` cell budget** so One UI never inflates a `2×2` widget into `3×2` or a `4×2` widget into `5×2`. Always declare `targetCellWidth` and `targetCellHeight` (API 31+) alongside legacy `minWidth`/`minHeight`.

| Attribute | `2×2` Small Provider | `2×4` Medium Provider (`4w×2h`) | `4×4` Large Provider | Rationale |
|---|---|---|---|---|
| `android:targetCellWidth` | `2` | `4` | `4` | Exact Android 12+ / One UI grid drop size |
| `android:targetCellHeight` | `2` | `2` | `4` | Exact Android 12+ / One UI grid drop size |
| `android:minWidth` | `110dp` | `240dp` | `240dp` | Safely `< 132dp` (2 cover cells) and `< 268dp` (4 cover cells) so One UI never bumps up by +1 column |
| `android:minHeight` | `110dp` | `110dp` | `240dp` | Safely `< 140dp` (2 cover rows) and `< 292dp` (4 cover rows) |
| `android:minResizeWidth` | `110dp` | `110dp` | `180dp` | Allows shrinking smoothly on Fold cover without breaking |
| `android:minResizeHeight` | `110dp` | `110dp` | `180dp` | Allows user to compact any widget down cleanly |
| `android:maxResizeWidth` | `360dp` | `540dp` | `540dp` | Caps excessive stretch on unfolded landscape inner screen |
| `android:maxResizeHeight` | `480dp` | `480dp` | `640dp` | Allows `2×2` -> tall `2×4` vertical resize and tall `4×5` on inner screen |
| `android:resizeMode` | `horizontal\|vertical` | `horizontal\|vertical` | `horizontal\|vertical` | Enables full One UI resizing & Widget Stack compatibility |
| `android:widgetCategory` | `home_screen` | `home_screen` | `home_screen` | Standard home-screen placement |
| `android:updatePeriodMillis` | `0` | `0` | `0` | Disable legacy 30-min OS alarm; scheduling is owned centrally by our Refresh Interval engine (`WorkManager` / `AlarmManager`) |
| `android:previewLayout` | `@layout/widget_preview_2x2` | `@layout/widget_preview_2x4` | `@layout/widget_preview_4x4` | Crisp API 31+ vector/layout preview in One UI widget picker (plus `previewImage` fallback for API < 31) |

### 5.3 Anti-Clipping & One UI Verification Checklist
- **Never hardcode `width` on the Company Name `TextView`**: Always use `layout_width="0dp"` + `layout_weight="1"` (LinearLayout) with `android:maxLines="1"` and `android:ellipsize="end"`.
- **Disable system font inflation overflow inside widgets**: Use `dp`-equivalent text sizing or test with One UI Font Size set to step 5/8; cap percent capsule width with `minWidth` + `paddingHorizontal="5dp"` so `-12.34%` never truncates to `-12…`.
- **Handle `ACTION_APPWIDGET_OPTIONS_CHANGED` on Fold hinge events**: Samsung One UI fires `onAppWidgetOptionsChanged` whenever the user folds or unfolds the device. Recompute the width/height tier (`W1–W4`, `H1–H3`) and rebind the `RemoteViews` layout + `notifyAppWidgetViewDataChanged` immediately.
- **Avoid transparency pitfalls on One UI Dark Mode**: One UI has a user toggle `"Apply Dark mode to wallpaper"`; using opaque `#1C1C1E` (dark) and `#FFFFFF` (light) with a `0.5dp` hairline border guarantees readable contrast regardless of wallpaper dimming.

---

## 6. Architecture Recommendation: `RemoteViews ListView + RemoteViewsService` vs. Jetpack Glance `LazyColumn`

### 6.1 Side-by-Side Comparison

| Criterion | Classic `RemoteViews` `ListView` + `RemoteViewsService` (`RemoteViewsFactory`) | Jetpack Glance `LazyColumn` |
|---|---|---|
| **Vertical scrolling reliability on Samsung One UI** | **Excellent.** Native `ListView` widget collection backed by `RemoteViewsService` is the exact mechanism One UI Launcher and Widget Stacks optimize for. Scroll position is preserved across updates when using `notifyAppWidgetViewDataChanged()`. | **Moderate / fragile on One UI.** Uses `RemoteCollectionItems` (API 31+) or internal `GlanceRemoteViewsService` proxy (API < 31). Periodic state updates frequently reset scroll position to index 0 on One UI, and Fold cover↔inner transitions can stall until next refresh. |
| **Bitmap sparkline IPC memory (`TransactionTooLargeException`)** | **Safe for any watchlist size.** `RemoteViewsFactory.getViewAt(position)` renders and transfers sparkline `Bitmap`s **lazily per visible row** across Binder IPC. Even 50 tickers stay well under the 1 MB Binder cap. | **High risk with sparklines.** On API 31+, `LazyColumn` serializes *every* item's `RemoteViews` + inline `Bitmap` into one `RemoteCollectionItems` Parcelable per update. 15 tickers × 3 widgets with HD sparkline bitmaps can exceed the Binder limit and silently drop widget updates. |
| **In-app Theme (`Light / Dark / System`) & Invert Colors** | **Full deterministic control.** `RemoteViewsFactory` reads DataStore preferences directly and applies exact hex colors from `tokens.json` (plus pre-drawn rounded capsule shapes/colors) even when the user forces Light theme while Android OS is in Dark mode. | **Good, with caveats.** Glance `ColorProvider` supports programmatic colors, though custom rounded capsules with exact `5dp` radius + runtime colors still require bitmap/drawable workarounds on pre-API 31 devices. |
| **Fold Cover ↔ Inner responsive layout switching** | **Instant & explicit.** `onAppWidgetOptionsChanged` inspects exact `OPTION_APPWIDGET_MIN_WIDTH`/`HEIGHT` (and `OPTION_APPWIDGET_SIZES` on API 31+) and binds the exact `W1–W4` / `H1–H3` layout with zero Compose runtime startup overhead. | **Convenient DSL (`SizeMode.Responsive`),** but spawns Compose runtime / coroutine recomposition per widget on every fold/unfold resize event, adding noticeable latency on rapid hinge flips. |
| **Code ergonomics** | Higher boilerplate (3 XML widget layouts + 2 row XMLs + `RemoteViewsService` + `RemoteViewsFactory`). | Lower boilerplate (pure Kotlin Compose-like syntax). |

### 6.2 Final Recommendation
**Use Classic `RemoteViews` `ListView` + `RemoteViewsService` (`RemoteViewsFactory`)** for all three widget sizes (`2×2`, `2×4`, `4×4`).

**Justification**:
1. **Vertical scrolling is a core product requirement** across 11+ tickers on Samsung One UI (including Galaxy Z Fold cover/inner transitions and Widget Stacks). `ListView` + `RemoteViewsService` is the most reliable, scroll-position-preserving implementation on One UI.
2. **Custom Canvas-drawn sparklines with vertical gradient fills and dotted baselines** must be rendered to `Bitmap`s for Android widgets. Lazy per-row loading via `getViewAt()` completely eliminates `TransactionTooLargeException` risks regardless of how many tickers the user adds.
3. **Exact Settings parity** (forcing Light/Dark independently of OS night mode, and swapping gain/loss colors) is trivial and bug-free when `RemoteViewsFactory` resolves colors straight from the shared `DesignTokens` Kotlin object.

**Implementation notes for `RemoteViewsFactory`**:
- Render each row's sparkline `Bitmap` at exact physical pixels (`dp × displayMetrics.density`, e.g. `58dp × 21dp` at `3x` = `174 × 63 px`, `ARGB_8888`, ~`44 KB`) inside `getViewAt()` using the same shared pure-Canvas `SparklineDrawer` utility used by the Compose app (single source of truth for stroke width, gradient alpha, and dotted previous-close baseline!).
- Pass the resolved width & height tiers (`W1–W4`, `H1–H3`) via the `RemoteViewsService` intent `data` URI (e.g. `marketviewer://widget/$appWidgetId/$widthTier/$heightTier/$themeKey`) so One UI cleanly invalidates the `RemoteViewsFactory` cache whenever the widget crosses a breakpoint on Fold hinge transitions or theme changes.
- Always implement `getLoadingView()` with a matching height shimmer/placeholder XML row so scrolling fast never flashes default Android `"Loading..."` text.
- If the team later prefers Glance strictly for API 31+, cap sparkline bitmaps to `<= 120 × 48 px`, verify total serialized `RemoteCollectionItems` payload `< 400 KB`, and explicitly test scroll retention and Fold hinge transitions on Samsung One UI hardware.
