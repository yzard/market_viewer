# Home-Screen Widgets & Samsung One UI Specification — `market_viewer`

Complete visual, sizing, responsive-breakpoint, Samsung One UI (Galaxy Z Fold), and scrolling architecture specification for `info.zhuoyin.marketviewer` widgets. All color, typography, and sparkline tokens inherit from [tokens.md](tokens.md) and [tokens.json](tokens.json).

All app Settings—**Theme (`Light / Dark / System`)**, **Invert Gain/Loss Colors**, **Refresh Interval**, and **Watchlist Order** (persisted as an ordered list of symbols in DataStore)—apply synchronously to all widget instances. All widget dates and timestamps **MUST** format strictly in **`en-US` (`Locale.US`)** and **`America/New_York` (`EST`/`EDT`)** — never `Locale.getDefault()` / system locale (see [tokens.md](tokens.md) §2.1 & [sessions.md](sessions.md) §7).

> **v0.1.5 Denser Rows Note**: Based on Galaxy Z Fold 8 One UI device testing (v0.1.4), vertical row heights and outer container padding were tightened ~20–28% across all three widget sizes (`2×2`: `42–46dp → 33–35dp`, `2×4`: `42.5–48dp → 33–35dp`, `4×4`: `46.5–49dp → 37dp`; `32dp` compact floor on `H1 < 152dp`).
>
> **v0.1.6 Fold-8 Polish (`2×2` / `2×4` Whole-Row + Corner-Safe)**: Retesting v0.1.5 on physical Galaxy Z Fold 8 (One UI `24–28dp+` rounded corners) established: (1) exact **whole-row** `rowHeightDp` (`32–40dp`) and `maxVisibleFullRows` dynamically from available widget height so the last row is **never cut in half** (peek allowed only if `>= 12dp` + scroll pill); and (2) `2×2` horizontal and vertical insets derived from `@android:dimen/system_app_widget_background_radius` (API 31+, `24dp` fallback) with tightened inward spacing (`4dp` ticker↔sparkline gap, `28×16dp` sparkline, `13dp` horizontal / `8dp` vertical inset at `R = 28dp`) so One UI corners never clip text.
>
> **v0.1.7 Session-Subtitle Supersession (`2×2` / `2×4` ONLY)**: Supersedes v0.1.6 Option A's company-name row on **`2×2`** and **`2×4`** widgets while preserving **100% of v0.1.6 §3.5 corner-safe insets and whole-row math**: (1) **remove the gray company-name subtitle completely** on `2×2` and `2×4` (never restore company names on these two sizes); (2) place the **active extended-hours price** (`OVERNIGHT`, `PRE_MARKET`, `AFTER_HOURS`, whenever `activePrint != null`) directly in that `9.5sp` subtitle slot — `☾ 668.42` (`<glyph> <price>`) on narrow/standard `2×2` (`width < 188dp`), `☾ 668.42 -0.14%` on wide `2×2` (`>= 188dp`), and `☾ Overnight 668.42 -0.14%` / `☀ Pre 139.40 +0.43%` / `◐ Post 138.45 -0.26%` (`☾ 夜盘` / `☀ 盘前` / `◐ 盘后` in `zh-CN`) on `2×4`; (3) during **`REGULAR`**, **`PAUSED`**, **`WEEKEND`**, **`HOLIDAY`**, unavailable quotes (`SPCX`), or missing extended prints, set the subtitle to **`View.GONE`** so the bold ticker vertically centers with zero blank gap; and (4) keep **`4×4`** (company name + overnight/extended line) and the **app watchlist** completely unchanged. See **§3.5** and [round6-v017.md](round6-v017.md).

>
> **v0.1.9 Side-by-Side Rows (all three sizes) — supersedes the v0.1.7 stacked subtitle wherever width allows**: Each row is now one horizontal line: `symbol · session quote · sparkline · regular price block`. 2×2/2×4 never show the company name. **4×4 always shows the company name on line 2**, no longer swapping it with the session line. See **§3.6** and [round8-v019.md](round8-v019.md) §1. **Round 8b:** the sparkline is never hidden, full-precision cents are never dropped, and the session quote is a fixed-width, right-aligned column before the sparkline (§3.6.5, [round8b-widget-columns.md](round8b-widget-columns.md)). **Round 8c (current):** removes the footer (`caption_bar` and non-empty `widget_footer.xml`) on **`2×2` and `2×4` only** (`4×4` header & footer unchanged), keeps a distinct session vector icon (`session_overnight` moon / `session_pre_market` sunrise / `◐` `session_after_hours` twilight) to the left of every extended price at every level including `2×2` cover, and steps fonts slightly smaller overall (`28dp` / `33dp` whole-row floors) to gain +1 whole row on every `2×2`/`2×4` window and eliminate half rows everywhere (**§3.7**, [round8c-widget-footer-icons.md](round8c-widget-footer-icons.md)).

---

## 1. Widget Family Overview & Naming Convention

Three home-screen widget providers are exposed in the Android widget picker, modeled directly on the **iOS Stocks** widget family (Small, Medium, Large) with **vertical list scrolling** across the full watchlist:

| Widget Name | Picker Footprint (`W × H`) | iOS Stocks Equivalent | Reference Canvas (`dp`) | Adaptive Row Height (`dp`) | Visible Rows — Ref / Fold `5×6` Min | Mockups |
|---|---|---|---|---|---|---|
| **2×2 (Small)** | `2 cols × 2 rows` | iOS Small Watchlist | `168 × 162 dp` *(Fold cover min `132 × 140 dp`)* | **`32–40dp`** whole-row (`32.0–32.5dp` Ext · `36.0–36.5dp` Reg on `162dp`) | **4 whole** *(Ref)* · **3 whole** *(Fold `5×6`)* | [widget-2x2-session-overnight-dark.html](mockups/widget-2x2-session-overnight-dark.html) · [widget-2x2-session-overnight-light.html](mockups/widget-2x2-session-overnight-light.html) · [widget-2x2-session-regular-dark.html](mockups/widget-2x2-session-regular-dark.html) · [widget-2x2-session-pre-dark.html](mockups/widget-2x2-session-pre-dark.html) · [widget-2x2-session-corners-dark.html](mockups/widget-2x2-session-corners-dark.html) |
| **2×4 (Medium)** | `4 cols × 2 rows` *(2 rows tall × 4 cols wide)* | iOS Medium Watchlist | `336 × 162 dp` *(Fold cover min `268 × 140 dp`)* | **`32–40dp`** whole-row (`32.0–32.5dp` Ext · `36.0–36.5dp` Reg on `162dp`) | **4 whole** *(Ref)* · **3 whole** *(Fold `5×6`)* | [widget-2x4-session-overnight-dark.html](mockups/widget-2x4-session-overnight-dark.html) · [widget-2x4-session-overnight-light.html](mockups/widget-2x4-session-overnight-light.html) · [widget-2x4-session-regular-dark.html](mockups/widget-2x4-session-regular-dark.html) · [widget-2x4-session-post-dark.html](mockups/widget-2x4-session-post-dark.html) |
| **4×4 (Large)** | `4 cols × 4 rows` | iOS Large Watchlist | `336 × 346 dp` *(Fold cover min `268 × 292 dp`)* | **`37–39dp`** *(unchanged from v0.1.6: company name + extended line)* | **7+peek / 8 whole** *(Ref)* · **6 whole** *(Fold `5×6`)* | [widget-4x4-overnight-dark.html](mockups/widget-4x4-overnight-dark.html) · [widget-4x4-overnight-light.html](mockups/widget-4x4-overnight-light.html) · [widget-4x4-dark.html](mockups/widget-4x4-dark.html) · [widget-4x4-light.html](mockups/widget-4x4-light.html) |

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
> **v0.1.6 / v0.1.7 Authoritative Rules**: Follow **§3.5** below for corner-safe padding (`hInset = 12–15dp`, `vInset = 7–10dp`), `4dp` ticker↔sparkline gap + `28×16dp` sparkline, exact whole-row height (`32–40dp`), and the **v0.1.7 session-subtitle slot** (company name removed; active extended price `☾ 668.42` shown under ticker in extended sessions; `View.GONE` with vertically centered ticker during Regular / closed / unavailable).
- **Container Padding**: Corner-derived (`hInset = 13dp`, `vInset = 8dp` at One UI `R = 28dp`; `12dp` / `7dp` at Pixel `R = 24dp` fallback; `12dp` / `8dp` on `W1 < 155dp`). See §3.5.3.
- **Header**: **Omitted** to preserve maximum row density (matches iOS Stocks Small widget). During Regular hours, a compact scrollable footer item (`"Sun 10:48 PM ↻"`) sits below the last ticker. During extended/closed sessions, a fixed `16.5dp` bottom caption bar (`16dp` + `0.5dp` top rule) stays pinned at the bottom.
- **Row Height & Visible Count** (`+ 0.5dp` hairline divider between rows; exact whole-row formula in §3.5.4):
  - **Ref `162dp` (`R = 28dp` One UI / `R = 24dp` Pixel)**: **`4` whole rows** (`32.0dp` / `32.5dp` Extended · `36.0dp` / `36.5dp` Regular).
  - **Fold Cover `5×6` (`140dp`, `R = 28dp`)**: **`3` whole rows** (`35.5dp` Extended · `40.0dp` Regular).
- **Row Anatomy (Content Height: `26.5dp` left Extended / `14dp` left Regular / `29.5dp` right → zero vertical clip inside `32–40dp`)**:
  - **Tier S-Standard (`W2: 155dp <= width < 240dp`, e.g. `168dp` at `R = 28dp`)**:
    - Inner width: `168 - 26 = 142dp`.
    - Left (`weight(1f)` = `56dp` on `168dp`, `4dp` right gap): Ticker (`12.5sp Bold`, `LH 14dp`) + optional `1dp` gap + **session subtitle** (`9.5sp SemiBold tnum`, `LH 11.5dp`, `☾ 668.42` on `W < 188dp`; `☾ 668.42 -0.14%` on `W >= 188dp`; **`View.GONE` during Regular/closed/unavailable** so ticker vertically centers). **No company name.**
    - Middle (`28dp × 16dp`, `4dp` left / `6dp` right gaps): Mini intraday sparkline (`1.2dp` stroke + vertical gradient; dotted baseline omitted).
    - Right (`48dp`, right-aligned): Price (`11.5sp SemiBold`, `LH 13dp`, `tnum`) + `1.5dp` gap + compact filled capsule (`46dp × 15dp`, `radius = 4dp`, `9.5sp SemiBold`, `-1.49%`).
  - **Tier S-Narrow (`W1: width < 155dp`, e.g. Fold cover `5×6` at `132dp`, `R = 28dp`)**:
    - Inner width: `132 - 24 = 108dp`.
    - **Sparkline hidden** (`6dp` ticker↔price gap).
    - Left (`weight(1f)` = `54dp` on `132dp`): Ticker (`12.5sp Bold`, `LH 14dp`) + optional session subtitle (`9.5sp SemiBold tnum`, `☾ 668.42`; `View.GONE` when regular/closed/unavailable). **No company name.**
    - Right (`48dp`, right-aligned): Price (`11.5sp SemiBold`, `LH 13dp`, `tnum`) + `1.5dp` gap + compact filled capsule (`48dp × 15dp`, `radius = 4dp`, `9.5sp SemiBold`, `-1.49%`).

### 3.2 `2×4` Widget (Medium: `4 cols × 2 rows`)
> **v0.1.6 / v0.1.7 Authoritative Rules**: Company name is **removed completely** on `2×4`; the subtitle slot displays the active extended-hours price + `%` change (`☾ Overnight 668.42 -0.14%` / `☀ Pre 139.40 +0.43%` / `◐ Post 138.45 -0.26%`, or `☾ 夜盘` / `☀ 盘前` / `◐ 盘后` in `zh-CN`) and hides (`View.GONE`, vertically centering the ticker) during Regular / closed / unavailable. Row height and insets follow the exact whole-row formula (`32–40dp`) in **§3.5** below.
- **Container Padding**: Corner-derived (`hInset = 13dp`, `vInset = 8dp` at One UI `R = 28dp`; `12dp` / `7dp` at Pixel `R = 24dp`; `12dp` / `8dp` on `W3 < 290dp`). See §3.5.3.
- **Header**: **Omitted** (matches iOS Stocks Medium widget). During Regular hours, a scrollable bottom footer shows `"Updated Mon 2:15 PM · Tap to refresh ↻"`. During extended/closed sessions, a fixed `16.5dp` bottom caption bar stays pinned at the bottom.
- **Row Height & Visible Count** (`+ 0.5dp` hairline divider between rows; exact whole-row formula in §3.5.4):
  - **Ref `162dp` (`R = 28dp` One UI / `R = 24dp` Pixel)**: **`4` whole rows** (`32.0dp` / `32.5dp` Extended · `36.0dp` / `36.5dp` Regular).
  - **Fold Cover `5×6` (`140dp`, `R = 28dp`)**: **`3` whole rows** (`35.5dp` Extended · `40.0dp` Regular).
- **Row Anatomy (Reference `336dp` at `R = 28dp`, inner width `310dp`; Content Height: `28.5dp` left Extended / `15.5dp` left Regular / `30.5dp` right → zero vertical clip inside `32–40dp`)**:
  - **Left (`weight(1f)`, `~168dp` on `336dp`, `118dp` on `268dp` `W3`)**: Ticker (`13.5sp Bold`, `LH 15.5dp`) + optional `1dp` gap + **session subtitle** (`9.5sp SemiBold tnum`, `LH 12dp`, `maxLines = 1`, `ellipsize = end`; **`View.GONE` during Regular/closed/unavailable** so ticker vertically centers). **No company name.**
  - **Middle (`56dp × 20dp`, `8–10dp` gaps)**: Full intraday sparkline (`1.3dp` stroke, gradient fill `0.26 -> 0.00` Dark / `0.20 -> 0.00` Light, dotted `0.9dp` previous-close baseline when in range). Narrowed to `48dp × 18dp` when `W3 < 290dp`.
  - **Right (`66–68dp`, right-aligned)**: Price (`12.5sp SemiBold`, `LH 13.5dp`, `tnum`) + `1.5dp` gap + filled percent capsule (`60dp × 15.5dp`, `radius = 4.5dp`, `10sp SemiBold`, `tnum`, white text; `56dp` on `W3`).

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
- **Unambiguous Trade Date vs. Wall-Clock Time (`4×4` & `2×4`, Unified in v0.1.8)**: Every widget clock timestamp includes its **calendar weekday (`EEE h:mm a`, e.g. `Sun 10:48 PM`)**, paired with an explicit **`trading day`** qualifier (`☾ Mon Dec 7 trading day` on `4×4` footer across both `W3` and `W4`; `☾ Mon Dec 7 trading day · Close · Fri Dec 4` on `2×4` `W4` and `☾ Dec 7 trading day · Fri Dec 4` on `2×4` `W3`; `zh-CN` uses **`交易日`** uniformly — see [round7-v018.md](round7-v018.md) §5) so `Dec 7` + `10:48 PM` can never be misread as Monday evening.
- **Unified Regular-Close Label (`Close · Fri Dec 4`) Across All Sizes**:
  - **`4×4`, `2×4`, and standard `2×2` (`W2 >= 155dp`)** all use the exact same unified label: **`Close · <EEE MMM d>`** (e.g., **`Close · Fri Dec 4`**) — replacing legacy mismatched `"Close: Fri Dec 4"`, `"Fri close"`, and `"Close · Dec 4"`.
  - **Ultra-narrow `2×2` Fold Cover (`W1 < 155dp`, e.g. `132dp` / `112dp` inner width)**: Documented shortest fallback drops `"Close · "` while preserving the full weekday + month + day: **`Fri Dec 4`** (`☾ Night` | `Fri Dec 4`). **`"Close · Fri 4"` is FORBIDDEN**, and dropping the weekday to `"Close · Dec 4"` is **FORBIDDEN** unless the weekday is already stated on the same line.
- **Regular `%` Capsule + Explicit Extended-Hours Readout**: Primary price, `%` capsule, and `1D` sparkline stay locked to the **official regular session** across all three widget sizes. Starting in **v0.1.7**, **`2×2` and `2×4` remove the gray company-name subtitle permanently** and reuse that `9.5sp` subtitle slot for each ticker's live extended-hours quote (`☾ 668.42` on standard/narrow `2×2`; `☾ Overnight 668.42 -0.14%` on `2×4`), omitting the subtitle (`View.GONE`, vertically centering the ticker) whenever the market is in `REGULAR` hours, closed/paused, or the ticker lacks a live extended print (with v0.1.8 Pre-Market waiting copy `☀ Pre · Awaiting quote` / `☀ 盘前 · 等待报价` on `2×4` and `4×4` at/after `4:00 AM` until first pre-market print; `2×2` stays `View.GONE` with `☀ Pre-Market` footer). **`4×4`** keeps company name during Regular / closed / overnight no-print rows and `☾ Overnight 138.07 -0.53%` during active extended sessions. Fixed bottom caption bars standardize on **`trading day`** / **`交易日`** in v0.1.8 (`☾ Overnight | Close · Fri Dec 4` on `2×2`; `☾ Mon Dec 7 trading day · Close · Fri Dec 4 | Sun 10:48 PM ↻` on `2×4` `W4`).
- **Locale-Matched Formatting**: Follows the resolved `AppLocale` (`en-US` 12h or `zh-CN` 24h `HH:mm`, see [language.md](language.md) §2–§3) — never mixing languages on the same widget.

### Per-Size Specification (Active Overnight / Pre-Market / After Hours — v0.1.7)

| Widget Size | Top Header | Visible Rows & Row Height | Row Line 2 (Active Extended Quote, `activePrint != null`) | Row Line 2 (Regular / Closed / Paused / No Extended Quote e.g. `IBKR`/`SPCX`) | Fixed Bottom Caption Bar (`0.5dp` top rule, unchanged from v0.1.6) |
|---|---|---|---|---|---|
| **`4×4` Large** (`336×346dp`) | `Stocks  Dec 7` + `[☾ Overnight]` (`[☾]` on `W3`) + **`Sun 10:48 PM ↻`** (`25dp`) | **7+peek** (`37dp` Ref) · **6–9 whole** (`37–39dp` adaptive; see §3.5) | **`☾ Overnight 138.07 -0.53%`** (`9.5sp` SemiBold `tnum`, `p.text` price; `☾ Night` on `W3 < 290dp`; `☀ Pre` / `◐ Post`; `zh-CN`: `☾ 夜盘` / `☀ 盘前` / `◐ 盘后`; Pre-Market waiting `H3`: `☀ Pre · Awaiting quote` / `W3`: `☀ Pre · Awaiting` / `zh-CN`: `☀ 盘前 · 等待报价`) | Normal Company Name (`10.5sp` Regular, 1-line ellipsis) | `height = 16dp`: Left **`Close · Fri Dec 4`** (`9sp` Medium `text.secondary`) · Right **`☾ Mon Dec 7 trading day`** (`9sp` SemiBold indigo, unified on `W3` & `W4` in v0.1.8; `zh-CN`: `☾ 12月7日 周一交易日` / `W3`: `☾ 12/7 周一交易日`) |
| **`2×4` Medium** (`336×162dp`) | *(Omitted — matches iOS Medium)* | **4 whole** (`32.0–32.5dp` Ext · `36.0–36.5dp` Reg) · **3–5 whole** (`32–40dp`; §3.5.4) | **Session Subtitle (`9.5sp` SemiBold `tnum`)**: `W4 >= 290dp`: **`☾ Overnight 668.42 -0.14%`** / `☀ Pre 139.40 +0.43%` / `◐ Post 138.45 -0.26%` (`zh-CN`: `☾ 夜盘` / `☀ 盘前` / `◐ 盘后`). `W3 260–289dp`: `☾ Night …`. `W3 < 260dp`: `☾ 668.42 -0.14%`. Pre-Market waiting `H3` (`quote != null`): **`☀ Pre · Awaiting quote`** (`W3`: `☀ Pre · Awaiting`; `zh-CN`: `☀ 盘前 · 等待报价`). **No company name.** | **`View.GONE`** — omitted (ticker vertically centers cleanly; never shows company name, `"—"`, or `"N/A"`) | `height = 16dp`: Left **`☾ Mon Dec 7 trading day · Close · Fri Dec 4`** (`9sp` Medium; `W3`: `☾ Dec 7 trading day · Fri Dec 4`; `zh-CN`: `☾ 12月7日 周一交易日 · 收盘 · 12月4日 周五` / `W3`: `☾ 12/7 周一交易日 · 收盘 · 12/4 周五`; After Hours: `◐ Post · Close · Fri Dec 4`) · Right **`Sun 10:48 PM ↻`** (`9sp` Medium `tnum`, tap to refresh) |
| **`2×2` Small** *(v0.1.7)* (`168×162dp`) | *(Omitted — matches iOS Small)* | **4 whole** (`32.0–32.5dp` Ext · `36.0–36.5dp` Reg) · **3–5 whole** (`32–40dp`; §3.5.4) | **Session Subtitle (`9.5sp` SemiBold `tnum`)**: `W < 188dp` (`W1` & standard `W2` `168dp`): **`☾ 668.42`** / `☀ 139.40` / `◐ 138.45` (price only; same EN & `zh-CN`). `W2 >= 188dp` (e.g. Fold Inner Landscape `196dp`): **`☾ 668.42 -0.14%`**. **No company name.** | **`View.GONE`** — omitted (ticker vertically centers cleanly; never shows company name, `"—"`, or `"N/A"`) | `height = 16dp`: Left **`☾ Overnight`** (`8.5sp` SemiBold indigo; `☾ Night` when date is wide) · Right **`Close · Fri Dec 4`** (`8.5sp` Medium `text.secondary`). **`W1 < 155dp` fallback**: Left **`☾ Night`** · Right **`Fri Dec 4`**. |

> **Closed / Paused / Early-Close Footer Short Forms**: During `PAUSED`, `HOLIDAY`, `WEEKEND_CLOSED`, and `EARLY_CLOSE`, use the exact Round 3c short forms in [sessions.md](sessions.md) §4.2–§4.3 (and `zh-CN` equivalents in [language.md](language.md) §3–§4). During normal `REGULAR` trading hours, omit the fixed bottom caption bar so the whole-row formula (§3.5) allocates the extra `16.5dp` cleanly across whole rows.

---

## 3.5 v0.1.6 / v0.1.7 Compact `2×2` & `2×4` — Session Subtitles, Whole-Row Formula & Corner-Safe Spacing

v0.1.6 solved three physical Galaxy Z Fold 8 issues (half-cut bottom rows, One UI `24–28dp` corner clipping, and cramped rows), but dropping per-row extended prices on `2×2` and `2×4` hid overnight/pre/post prices behind an ellipsized gray company name (`"Vanguard S…"`, `"NVIDIA Co…"`) that adds little value on a small home-screen glance card. **v0.1.7 permanently removes the company-name subtitle on `2×2` and `2×4` and dedicates that single-line slot exclusively to live extended-session prices** — while preserving **100% of v0.1.6's whole-row math (`32–40dp`), corner-safe insets, and `4dp` / `28×16dp` `2×2` column geometry**.

### 3.5.1 `2×2` / `2×4` Session-Subtitle Policy (Supersedes v0.1.6 Option A)

- **No Company Name on `2×2` or `2×4` (Ever)**: Never bind `ticker.name` to `R.id.company` on `WidgetSize.Small` (`2×2`) or `WidgetSize.Medium` (`2×4`) in any market state.
- **Active Extended Sessions (`OVERNIGHT`, `PRE_MARKET`, `AFTER_HOURS`)**:
  - When `quote.activePrint(schedule) != null`, set `R.id.company` to `View.VISIBLE` and render the formatted session subtitle (marker + extended price, plus `%` change where width allows; see §3.5.2).
  - Keep `R.id.session_glyph` (the inline icon beside `R.id.symbol`) strictly `View.GONE` so the top symbol line stays clean for 4–5 character symbols (`NVDA`, `GOOGL`, `BRK-B`).
- **Regular Hours (`Session.REGULAR`, including early-close regular hours)**:
  - Set `R.id.company` to **`View.GONE`**. Because `@+id/columns` has `android:gravity="center_vertical"` and `@+id/identity` wraps its content, the bold ticker **vertically centers cleanly** with zero blank `9.5sp` gap underneath.
  - Because row minimum height (`32dp`) is governed by the right-hand price + capsule stack (`29.5–30.5dp`), the §3.5.4 whole-row formula stays **identical**: `36.0–36.5dp` in Regular hours (no bottom caption bar) and `32.0–32.5dp` in Extended hours (with `16.5dp` caption bar), fitting **4 whole rows** at `162dp` in both modes!
- **Closed / Paused / Holiday / Weekend (`!session.active`)**:
  - **Rule — OMIT subtitle (`View.GONE`, ticker vertically centered).** Do **not** carry forward a stale prior-session extended print during the `8–9 PM ET` daily pause, weekends, or holidays. `quote.activePrint(schedule)` already returns `null` when `!session.active`, keeping `2×2` and `2×4` 100% honest and consistent with `4×4`, the Stock List, and the fixed bottom caption bar (`Paused · 9 PM` / `Closed · Sun 9p` / `Holiday · 9 PM`).
- **Unavailable Quotes (`SPCX`) & Tickers Without an Extended Print Yet (`IBKR` overnight)**:
  - **Rule — OMIT subtitle (`View.GONE`, ticker vertically centered).** Never render `"—"`, `"N/A"`, `"No trades"`, or the company name beneath the ticker.
- **Unchanged Surfaces**:
  - **`4×4` Large Widget**: **Unchanged from v0.1.6** — keeps Company Name during Regular / closed / no-print rows, and keeps its per-row extended line (`☾ Overnight 138.07 -0.53%`) during active extended sessions.
  - **App Watchlist (`StockList.kt`)**: **App watchlist unchanged.** Full phone (`393dp`) and Two-Pane sidebar (`324–360dp`) rows have `68–74dp` height and ample horizontal width for both Company Name and the dedicated extended-hours sub-row.
- **v0.1.7 Session Mockups**:
  - `2×2`: [widget-2x2-session-overnight-dark.html](mockups/widget-2x2-session-overnight-dark.html) · [widget-2x2-session-overnight-light.html](mockups/widget-2x2-session-overnight-light.html) · [widget-2x2-session-regular-dark.html](mockups/widget-2x2-session-regular-dark.html) · [widget-2x2-session-pre-dark.html](mockups/widget-2x2-session-pre-dark.html) · [widget-2x2-session-corners-dark.html](mockups/widget-2x2-session-corners-dark.html)
  - `2×4`: [widget-2x4-session-overnight-dark.html](mockups/widget-2x4-session-overnight-dark.html) · [widget-2x4-session-overnight-light.html](mockups/widget-2x4-session-overnight-light.html) · [widget-2x4-session-regular-dark.html](mockups/widget-2x4-session-regular-dark.html) · [widget-2x4-session-post-dark.html](mockups/widget-2x4-session-post-dark.html)

### 3.5.2 Session Subtitle Typography, Color Tokens & Exact Bilingual Formats (`2×2` and `2×4`)

- **Typography (`type.widgetExtendedSub`, applied to `R.id.company` via `COMPLEX_UNIT_DIP`)**:
  - **Font Size**: **`9.5dp`** (`9.5sp` dp-equivalent) across both `2×2` and `2×4` (fits cleanly inside `32.0dp` rows: `26.5dp` total left height on `2×2`, `28.5dp` on `2×4` including CJK).
  - **Weight**: **SemiBold (`600`)** (`fontFamily="sans-serif-medium"` + `textFontWeight="600"` on API 28+, or `StyleSpan(Typeface.BOLD)` on `SpannableString` matching `4×4`'s `extendedWidgetLine`).
  - **Line Height & Tracking**: `11.5dp` (`2×2`) / `12.0dp` (`2×4`), `letterSpacing = -0.1sp` (`-0.01em`), `includeFontPadding = false`, `layout_marginTop = 1dp`, **`fontFeatureSettings = "tnum"`** (add `tnum` to `R.id.company` in `widget_row.xml`).
  - **Overflow & Max-Width Contract**: `maxLines = 1`, `ellipsize = end`, bounded strictly by `@+id/identity` (`layout_width = 0dp`, `layout_weight = 1` → `56dp` on `168dp` `2×2`, `54dp` on `132dp` `2×2`, `168dp` on `336dp` `2×4`, `118dp` on `268dp` `2×4`). Never wraps or encroaches on the `4dp`/`8dp` sparkline gap or price column.
- **Color Tokens (All `>= 4.5:1` WCAG AA on `#1C1C1E` Dark & `#FFFFFF` Light)**:
  - **Session Marker / Label (`☾`, `☾ Overnight`, `☾ Night`, `☀`, `☀ Pre`, `◐`, `◐ Post`, `☾ 夜盘`, `☀ 盘前`, `◐ 盘后`)**: `color.session.<key>.glyph` / `chipText` — Overnight `#9E9BFF` D / `#4338CA` L; Pre-Market `#64D2FF` D / `#006B9A` L; After Hours `#BF94FF` D / `#6001D2` L (`sessions.md` §4 / `Session.tint(p)`).
  - **Session Price (`668.42`, `138.07`)**: **`color.text.secondary`** (`#8E8E93` D [`5.25:1`] / `#6C6C70` L [`5.18:1`]) — establishes calm visual hierarchy below the `#FFFFFF`/`#000000` ticker and subordinate to the primary right-hand regular price (`11.5–12.5sp`, `color.text.primary`). Never tint raw prices green/red.
  - **Session `%` Change (`-0.14%`, `+0.43%`, when shown)**: `color.market.<resolved>.text` (`#30D158` / `#FF453A` Dark; `#248A3D` / `#D70015` Light; `#AEAEB2` / `#6C6C70` when `0.00%`), **honoring `invertGainLoss`**.
- **Exact Format Strings (EN & `zh-CN`) & Width Proof (`9.5sp` SemiBold `tnum`)**:

| Size & Width Tier | Left Col (`R=28dp`) | Overnight (`EN` / `zh-CN`) | Pre-Market (`EN` / `zh-CN`) | After Hours (`EN` / `zh-CN`) | Measured Width (`3-dig` / `4-dig`) |
|---|---|---|---|---|---|
| **`2×2` Narrow `W1` (`< 155dp`)** *(Fold Cover `5×6` `132dp`)* | `54dp` | `☾ 668.42` / `☾ 668.42` | `☀ 139.40` / `☀ 139.40` | `◐ 138.45` / `◐ 138.45` | `36.9dp` / `42.2dp` (`+11.8–17.1dp` spare) |
| **`2×2` Std `W2-Std` (`155–187dp`)** *(Ref `168dp`, Inner Port `168dp`)* | `56dp` *(min `43dp` @ `155dp`)* | `☾ 668.42` / `☾ 668.42` | `☀ 139.40` / `☀ 139.40` | `◐ 138.45` / `◐ 138.45` | `36.9dp` / `42.2dp` (`+13.8–19.1dp` spare) |
| **`2×2` Wide `W2-Wide` (`188–239dp`)** *(Fold Inner Land `196dp`)* | `84dp` *(min `76dp` @ `188dp`)* | `☾ 668.42 -0.14%` / *(same)* | `☀ 139.40 +0.43%` / *(same)* | `◐ 138.45 -0.26%` / *(same)* | `67.5dp` / `72.8dp` (`+11.2–16.5dp` spare) |
| **`2×4` Tight `W3-Min` (`240–259dp`)** *(Min resized `240dp`)* | `90–109dp` | `☾ 668.42 -0.14%` / *(same)* | `☀ 139.40 +0.43%` / *(same)* | `◐ 138.45 -0.26%` / *(same)* | `67.5dp` / `72.8dp` (`+17.2–22.5dp` spare) |
| **`2×4` Med `W3` (`260–289dp`)** *(Fold Cover `5×6` `268dp`)* | `118dp` | `☾ Night 668.42 -0.14%` / `☾ 夜盘 668.42 -0.14%` | `☀ Pre 139.40 +0.43%` / `☀ 盘前 139.40 +0.43%` | `◐ Post 138.45 -0.26%` / `◐ 盘后 138.45 -0.26%` | `84.6–92.3dp` (`+25.7dp` spare) |
| **`2×4` Full `W4` (`>= 290dp`)** *(Ref `336dp`, Cover `4×5` `312dp`)* | `168dp` *(`144dp` @ `312dp`)* | `☾ Overnight 668.42 -0.14%` / `☾ 夜盘 668.42 -0.14%` | `☀ Pre 139.40 +0.43%` / `☀ 盘前 139.40 +0.43%` | `◐ Post 138.45 -0.26%` / `◐ 盘后 138.45 -0.26%` | `84.6–110.1dp` (`+34–58dp` spare) |

- **Why `2×2` (`width < 188dp`) Shows `<glyph> <price>` Without `%`**: Measured at `9.5sp` SemiBold `tnum`, `☾ 668.42 -0.14%` requires **`67.5dp`** and even bare `668.42 -0.14%` requires **`59.7dp`** (`61.8dp` with `+1.24%`, `65.0dp` for 4-digit `1042.50 -1.24%`). All exceed the `56dp` (`168dp` Ref) and `54dp` (`132dp` Fold Cover `5×6`) ticker columns and would ellipsize the `%` or clip the price. `<glyph> <price>` (`36.9dp` for 3-digit, `42.2dp` for 4-digit) preserves full price legibility and clear session identity (`☾` / `☀` / `◐`) even down to `155dp` (`43dp` col) with **zero truncation**, while wide `2×2` (`>= 188dp`, e.g., Fold Inner Landscape `196dp`, `84dp` col) cleanly appends `%`.
- **Single-Line Ellipsis Policy (`4×4` Company Name & Extreme 6-Digit Prices)**: Keep `maxLines = 1`, `ellipsize = end` on `R.id.company` across all widget sizes so neither `4×4` company names nor rare 6-digit prices (e.g. `BRK-A`) can ever wrap to 2 lines and break the deterministic whole-row pitch.
- **Bilingual Reuse**: Reuses existing [language.md](language.md) §4.7 keys (`session_overnight`, `session_overnight_short`, `session_pre_short`, `session_post_short`) and `Session.glyph` (`☾`, `☀`, `◐`); **zero new string keys required**.

### 3.5.3 `2×2` Corner-Safe Spacing & Horizontal Column Geometry (`R = 28dp` One UI Proof)

Mockup with `28dp` corner radius overlay (v0.1.7 session subtitles): [widget-2x2-session-corners-dark.html](mockups/widget-2x2-session-corners-dark.html) *(v0.1.6 reference: [widget-2x2-corners-dark.html](mockups/widget-2x2-corners-dark.html) · [widget-2x2-corners-light.html](mockups/widget-2x2-corners-light.html))*.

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
| **Ticker + Session Subtitle Column** | **`weight(1f)`** (`56dp` on `168dp`; `43dp` min at `155dp`) | **`weight(1f)`** (`54dp` on `132dp`) | Extended: `☾ 668.42` (`9.5sp`, `36.9dp`); Regular/Closed/No-print: `View.GONE` (ticker centered). No company name. |
| **Ticker ↔ Sparkline Gap** | **`4dp`** *(preserved from v0.1.6)* | *(sparkline hidden)* | Pulls ticker + sparkline inward together |
| **Sparkline (`W × H`)** | **`28 × 16 dp`** *(preserved from v0.1.6)* | Hidden (`0dp`) | `1.2dp` stroke, gradient fill, no baseline |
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

## 3.6 v0.1.9 Side-by-Side Rows (`2×2`, `2×4`, `4×4`)

Mockups (round 8b current): [widget-2x2-sparkline-sessioncol-overnight-dark](mockups/widget-2x2-sparkline-sessioncol-overnight-dark.html) · [light](mockups/widget-2x2-sparkline-sessioncol-overnight-light.html) · [widget-2x2-cover-sparkline-overnight-dark](mockups/widget-2x2-cover-sparkline-overnight-dark.html) · [widget-2x4-sessioncol-overnight-dark](mockups/widget-2x4-sessioncol-overnight-dark.html) · [light](mockups/widget-2x4-sessioncol-overnight-light.html) · [widget-4x4-sessioncol-overnight-dark](mockups/widget-4x4-sessioncol-overnight-dark.html) *(earlier round 8 archive: `widget-*-sidebyside-overnight-*`)*

### 3.6.1 Row anatomy (original round 8 — superseded by §3.6.5 / round 8b)
> **Round 8b:** session quote position, `widget_row.xml` weights/widths, and removal of the old L4 stacked slot are superseded by **§3.6.5** and [round8b-widget-columns.md](round8b-widget-columns.md) §1.
```
2×2 / 2×4:  [SYMBOL][4–6dp][☾ 668.42 −0.14%] ……… [8dp][sparkline][8dp][ 670.11 ]
                                                                    [ +1.24% ]
4×4:        [SYMBOL][6dp][☾ 668.42 −0.14%] ……… [8dp][sparkline][8dp][ 670.11 ]
            [Company name, 10.5sp secondary  ]                      [ +1.24% ]
```
- `widget_row.xml`: `@+id/identity` becomes a vertical `LinearLayout`. Its first child is a horizontal `LinearLayout` `@+id/line1` holding `R.id.symbol` (`wrap_content`, `maxWidth 56dp` 2×2 / `64dp` otherwise) and a new `R.id.session_inline` (`0dp`, `weight 1`, `maxLines 1`, `ellipsize none`, `fontFeatureSettings "tnum"`), both baseline-aligned (`baselineAligned = true`). `R.id.company` stays as line 2: used for the 4×4 company name and for the 2×2 W1 stacked fallback (L4) only.
- The gap between symbol and session quote is `4dp` (2×2) or `6dp` (2×4/4×4).
- Session quote spans: glyph in `session.tint(p)`, price in `p.secondary`, `%` in `p.market(percent, invert).text` (neutral `0.00%`). In L3, the price takes `session.tint(p)`.

### 3.6.2 Sizes (dp-equivalent)

| | 2×2 | 2×4 | 4×4 |
|---|---|---|---|
| Symbol | `14` Bold `LH 16.5` | `15` Bold `LH 18` | `15` Bold `LH 18` |
| Session quote | `10.5` SemiBold | `11.5` SemiBold | `11.5` SemiBold |
| Company (line 2) | never (round 8b removes the L4 stacked slot) | never | `10.5` Regular `LH 12.5`, every session; spans the symbol slot and the session column |
| Sparkline | `28×16` at L0–L4, **never hidden** (round 8b; `24×15` at L5, `16×14` minimum at L6) | `56×20` (`48×18` below `330dp`); floor `40` | `58×21` (`50×19` below `330dp`); floor `40` |
| Price | `13` SemiBold `LH 15`, col `48dp` | `13.5` SemiBold `LH 15`, col `64dp` (`60` W3) | `14` SemiBold `LH 16`, col `68dp` (`62` W3) |
| `%` capsule | `48×15.5`, `10sp`, `r 4` | `62×15.5`, `10.5sp`, `r 4.5` (`58` W3) | `64×17`, `11sp`, `r 4.5` (`60` W3) |
| Right column height | `31.5dp` | `31.5dp` | `34.5dp` |
| Row min / formula | `32dp` / §3.5.4 unchanged | `32dp` / §3.5.4 unchanged | `37dp` / §3.5.4 unchanged |

### 3.6.3 Width-fit ladder (widget-wide, round 8b)
> **Round 8b:** replaces the original round 8 L0–L4 ladder (see [round8b-widget-columns.md](round8b-widget-columns.md) §2). No level hides the sparkline and no level drops cents from the session price. See §3.6.5.

| Level | Session quote (2×2 and 2×4/4×4) | Sparkline |
|---|---|---|
| L0 | `☾ 668.42 +0.14%` | shown |
| L1 | `☾ 668.42` | shown |
| L2 | `668.42` (tinted, no glyph) | shown |
| L3 | `668.42`, fonts −0.5…−1sp, gaps tighter | shown |
| L4 | 2×2: fonts `12 / 9.5 / 12`; 2×4/4×4: fonts −1…−2sp | 2×2 `28×16`; 2×4/4×4 `44` |
| L5 | 2×2: fonts `11 / 9 / 11`; 2×4/4×4: session `10` | 2×2 `24×15` (+spare); 2×4/4×4 `40` (floor) |
| L6 (cover) | full session price `668.42`, fonts `9 / 8 / 9.5`, capsule `7.5` (L6-stacked under sparkline only on overflow) | `16×14` inline floor (expands to `~18–20×14` on `132dp`) |

`symbolSlot = innerWidth − (g1 + sessionCol) − g2 − sparkW − g3 − priceCol`. The level is the lowest one at which `max(min(measure(symbol), 3.0em·sp)) ≤ symbolSlot`. Expected levels: 2×2 ref **L4**, inner landscape **L2**, Fold cover `152` **L5**, `132` **L6**. 2×4/4×4 are **L0**, except the `268dp` cover, which is **L1**.

### 3.6.4 Session states
| State | Row line 1 (after symbol) | Sparkline |
|---|---|---|
| Active extended print | per level | per level |
| Pre-market or post-market waiting | empty | shown |
| Regular / paused / closed / no print / unavailable | empty | shown |

The caption bar, header, footer, `Close · Fri Dec 4` labels and `trading day` / `交易日` copy are unchanged from v0.1.8. The caption bar remains the place that names the session (`☾ Overnight`), which is why rows show only the glyph.

### 3.6.5 Round 8b — right-aligned session column
- Row order: `[symbol (0dp, weight 1)] [g1 + sessionCol, gravity end] [g2] [sparkline] [g3] [priceCol]`. Everything right of the symbol has a fixed width for the whole widget, so the sparkline is at the same `x` on every row.
- The widest formatted session quote in the watchlist sets the column width for every row. Only when even L6 inline cannot fit a readable symbol (`width < 240dp`, `symbolSlot < 0.85 × need`) does the full-precision session price stack under the sparkline (`28×12`) inside a fixed-width middle column.
- A row without an extended print keeps the column with `""`. If no row has a print, `R.id.session_quote` is `GONE` widget-wide and the ladder is rerun without the column.
- `R.id.price.setWidth(priceCol)` and `R.id.change.setWidth(cap)` pin the price block width.
- Exact per-device sizes, the `132dp` cover analysis, and the tests are in [round8b-widget-columns.md](round8b-widget-columns.md).

### 3.6.6 Supersessions
- §3.1 and §3.2 "session subtitle under ticker" → removed entirely (round 8b; the 2×2 W1 fallback L4 is deleted).
- §3.3 and the §3.4 per-size table "4×4 company name OR extended line" → 4×4 **company name always on line 2** plus the session quote on line 1.
- §3.5.2 subtitle sizes `9.5sp` → §3.6.2 (amended by §3.7). §3.5.3 insets are unchanged.
- §4 `W1: < 155dp` "Sparkline: Hidden" → superseded by §3.6.3 / §3.7 (sparkline is always shown, `≥ 16×13dp` inline floor).

---

## 3.7 v0.1.9 Round 8c — Footer-Free `2×2`/`2×4`, Always-On Session Icons & Compact Whole Rows

Authoritative spec: [round8c-widget-footer-icons.md](round8c-widget-footer-icons.md). Builds on §3.6 / Round 8b (sparkline always visible, right-aligned session column, full-precision prices with cents) and amends it as follows:

- **Footer removed on `2×2` and `2×4` only**: Both `R.id.caption_bar` + `R.id.caption_rule` (`16.5dp`) and the scrollable `widget_footer.xml` item (when watchlist is non-empty) are omitted on `WidgetSize.Small` and `WidgetSize.Medium`. **`4×4` header (`27.5dp`) and fixed bottom caption bar (`16.5dp`) remain unchanged.**
- **Refresh affordances**: Tapping any ticker row on `2×2`/`2×4` opens `MainActivity` (which immediately runs Round 8 item 4 `ON_START` launch refresh and updates all widgets); periodic WorkManager/AlarmManager and best-effort screen-on/unlock refresh (`ACTION_SCREEN_ON` + `ACTION_USER_PRESENT`) continue unchanged. Dedicated in-widget `↻` / caption-bar manual refresh remains on `4×4` (see [round8c-widget-footer-icons.md](round8c-widget-footer-icons.md) §1.2 for the `Interval.Manual` trade-off).
- **Session icon on every extended row (`2×2`, `2×4`, `4×4`)**: No ladder level drops the icon. `R.id.session_col` (fixed-width, `gravity="end|center_vertical"`, directly left of the sparkline) holds `R.id.session_icon` (tinted vector `Bitmap`, `7.0–9.5dp`) to the left of `R.id.session_quote` (full-precision price in `color.text.secondary`, plus `%` at L0):
  - Overnight: `R.drawable.session_overnight` (crescent moon, `#9E9BFF` D / `#4338CA` L).
  - Pre-Market: `R.drawable.session_pre_market` (sunrise over horizon, `#64D2FF` D / `#006B9A` L).
  - After Hours: `R.drawable.session_after_hours` refined to twilight half-disc `◐` (`#BF94FF` D / `#6001D2` L) so all three icons are 100% shape-distinct at `7–9.5dp`.
  - Rows without an extended print hide `R.id.session_icon` and set `R.id.session_quote` to `""` inside the same fixed-width `R.id.session_col` so the sparkline never shifts. Regular hours hide `R.id.session_col` widget-wide (`View.GONE`).
- **Slightly smaller fonts overall & whole-row counts (`minRowDp`: `28.0dp` on `2×2`/`2×4`, `33.0dp` on `4×4`; `maxWholeRowDp = 40.0dp` everywhere, zero half rows)**:
  - Base fonts (`L0`): `2×2` `12.5 / 9.5 / 11.5 / 9` (`43×13.5` cap, `28×15` spark); `2×4` `13.5 / 10.5 / 12 / 9.5` (`56×13.5` cap, `54×18` spark); `4×4` `13.5 / 10.5 / 9.5 comp / 12.5 / 10` (`58×15` cap, `56×19` spark).
  - `2×2` expected extended levels: ref `168` & inner port `168` **L3** (`11/8.5/10.5/8`, `7.5dp` icon, `28×15` spark); inner land `196` **L1** (`12.5/9.5/11.5/9`); cover `152` **L4** (`10/8/10/8`, `25×14` spark); cover `132` **L5** (`8.5/7.5/8.5/7`, `7.0dp` icon, full `668.42`, `16–18×13` spark; L5-stacked fallback only on overflow).
  - Whole-row counts (`Overnight` / `Regular`):
    - `2×2` & `2×4` (identical Overnight & Regular): **5 / 5** ref `162dp` (`29.0`/`28.5dp`), **4 / 4** cover `5×6` `140dp` (`30.5dp`), **5 / 5** cover `4×5` `180dp` (`32.0dp`), **6 / 6** inner port `200dp` (`30.0dp`), **4 / 4** inner land `156dp` (`34.5dp`).
    - `4×4` (header & footer unchanged): **8 / 9** ref `346dp`, **7 / 7** cover `5×6` `292dp`, **9 / 9** cover `4×5` `368dp`, **10 / 10** inner port `408dp`, **7 / 8** inner land `320dp`.
- **Corner safety**: `hInset` / `vInset` unchanged from §3.5.3; bottom-row capsule clears One UI `R = 28dp` by `≥ 4.4dp` (`~5.9dp` at capsule radius).
- **Mockups (round 8c current)**: [widget-2x2-nofooter-overnight-dark](mockups/widget-2x2-nofooter-overnight-dark.html) · [light](mockups/widget-2x2-nofooter-overnight-light.html) · [widget-2x2-cover-nofooter-overnight-dark](mockups/widget-2x2-cover-nofooter-overnight-dark.html) · [light](mockups/widget-2x2-cover-nofooter-overnight-light.html) · [widget-2x4-nofooter-overnight-dark](mockups/widget-2x4-nofooter-overnight-dark.html) · [light](mockups/widget-2x4-nofooter-overnight-light.html) · [widget-4x4-icons-overnight-dark](mockups/widget-4x4-icons-overnight-dark.html) · [light](mockups/widget-4x4-icons-overnight-light.html) · [widget-sessions-pre-post-dark](mockups/widget-sessions-pre-post-dark.html) · [light](mockups/widget-sessions-pre-post-light.html).

---

## 4. Size-Dependent Layout Breakpoints

Widget layouts switch dynamically using `AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH` / `MIN_HEIGHT` (and `OPTION_APPWIDGET_SIZES` on Android 12+ API 31+) inside `onAppWidgetOptionsChanged()`:

| Width Tier (`minWidthDp`) | Layout Columns | Sparkline | Capsule (`W × H`, Font) | Row Subtitle (`2×2`/`2×4` v0.1.7 · `4×4` v0.1.6) |
|---|---|---|---|---|
| **W1: `< 155dp`** *(Fold cover `5×6` 2×2)* | 2-column (Left + Right, `hInset = 11–12dp`) | Hidden | `48 × 15 dp` (`9.5sp`) | **`2×2`**: `☾ 668.42` (`9.5sp`, extended only; `View.GONE` regular/closed/unavailable). No company name. |
| **W2: `155dp – 239dp`** *(Phone & Fold inner 2×2)* | 3-column compact (`hInset = 12–13dp`, `4dp`/`6dp` gaps) | `28 × 16 dp` (no baseline) | `46 × 15 dp` (`9.5sp`, `48dp` col) | **`2×2`**: `☾ 668.42` (`W < 188dp`) / `☾ 668.42 -0.14%` (`W >= 188dp`, `9.5sp`, extended only; `View.GONE` regular/closed). No company name. |
| **W3: `240dp – 289dp`** *(Fold cover `5×6` 2×4 & 4×4)* | 3-column medium | `48 × 18 dp` (`2×4`) / `50 × 19 dp` (`4×4`, baseline) | `56 × 15.5 dp` (`10sp`) | **`2×4`**: `☾ Night 668.42 -0.14%` (`260–289dp`; `☾ 668.42 -0.14%` `< 260dp`; `View.GONE` regular/closed). **`4×4`**: Company (`10.5sp`) or `☾ Night …` (`9.5sp`). |
| **W4: `>= 290dp`** *(Standard 2×4, 4×4, Fold inner)* | 3-column full | `56 × 20 dp` (`2×4`) / `58 × 21 dp` (`4×4`, baseline) | `60 × 15.5 dp` (`2×4`) / `60 × 16 dp` (`4×4`, `10sp`) | **`2×4`**: `☾ Overnight 668.42 -0.14%` / `☀ Pre …` / `◐ Post …` (`9.5sp`; `View.GONE` regular/closed). **`4×4`**: Company (`10.5sp`) or `☾ Overnight …` (`9.5sp`). |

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
- **Never hardcode `width` on the Subtitle / Company `TextView` (`R.id.company`)**: Always keep it inside `layout_width="0dp"` + `layout_weight="1"` (`@+id/identity`) with `android:maxLines="1"`, `android:ellipsize="end"`, and `android:fontFeatureSettings="tnum"`.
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
