# Home-Screen Widgets & Samsung One UI Specification — `market_viewer`

Complete visual, sizing, responsive-breakpoint, Samsung One UI (Galaxy Z Fold), and scrolling architecture specification for `info.zhuoyin.marketviewer` widgets. All color, typography, and sparkline tokens inherit from [tokens.md](tokens.md) and [tokens.json](tokens.json).

All app Settings—**Theme (`Light / Dark / System`)**, **Invert Gain/Loss Colors**, **Refresh Interval**, and **Watchlist Order**—apply synchronously to all widget instances. All widget dates and timestamps **MUST** format strictly in **`en-US` (`Locale.US`)** and **`America/New_York` (`EST`/`EDT`)** — never `Locale.getDefault()` / system locale (see [tokens.md](tokens.md) §2.1 & [sessions.md](sessions.md) §7).

---

## 1. Widget Family Overview & Naming Convention

Three home-screen widget providers are exposed in the Android widget picker, modeled directly on the **iOS Stocks** widget family (Small, Medium, Large) with **vertical list scrolling** across the full watchlist:

| Widget Name | Picker Footprint (`W × H`) | iOS Stocks Equivalent | Reference Canvas (`dp`) | Visible Rows (No Clip) | Mockups |
|---|---|---|---|---|---|
| **2×2 (Small)** | `2 cols × 2 rows` | iOS Small Watchlist | `168 × 162 dp` *(Fold cover min `132 × 140 dp`)* | **3 rows** | [widget-2x2-dark.html](mockups/widget-2x2-dark.html) · [widget-2x2-light.html](mockups/widget-2x2-light.html) · [widget-2x2-overnight-dark.html](mockups/widget-2x2-overnight-dark.html) · [widget-2x2-overnight-light.html](mockups/widget-2x2-overnight-light.html) |
| **2×4 (Medium)** | `4 cols × 2 rows` *(2 rows tall × 4 cols wide)* | iOS Medium Watchlist | `336 × 162 dp` *(Fold cover min `268 × 140 dp`)* | **3 rows** | [widget-2x4-dark.html](mockups/widget-2x4-dark.html) · [widget-2x4-light.html](mockups/widget-2x4-light.html) · [widget-2x4-overnight-dark.html](mockups/widget-2x4-overnight-dark.html) · [widget-2x4-overnight-light.html](mockups/widget-2x4-overnight-light.html) |
| **4×4 (Large)** | `4 cols × 4 rows` | iOS Large Watchlist | `336 × 346 dp` *(Fold cover min `268 × 292 dp`)* | **6 rows** *(5 on tightest 5×6 cover)* | [widget-4x4-dark.html](mockups/widget-4x4-dark.html) · [widget-4x4-light.html](mockups/widget-4x4-light.html) · [widget-4x4-overnight-dark.html](mockups/widget-4x4-overnight-dark.html) · [widget-4x4-overnight-light.html](mockups/widget-4x4-overnight-light.html) |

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

## 3. Detailed Widget Layouts & Exact Row Math

### 3.1 `2×2` Widget (Small)
- **Container Padding**: `12dp` horizontal, `9dp` vertical (`10dp` horizontal, `8dp` vertical when `width < 155dp`).
- **Header**: **Omitted** to preserve maximum row density (matches iOS Stocks Small widget). A compact `28dp` scrollable footer item (`"Sun 10:48 PM ↻"`, always `EEE h:mm a` in `Locale.US`) sits below the last ticker.
- **Row Height & Visible Count**:
  - Standard (`width >= 155dp`, height `~162dp`): **`46dp` row height** -> `3 × 46dp = 138dp` + `18dp` vertical padding = `156dp` (**3 full rows visible**, scrolling reveals all 11 tickers).
  - Ultra-compact Fold cover (`width < 155dp`, height `~140dp`): **`40dp` row height** -> `3 × 40dp = 120dp` + `16dp` padding = `136dp` (**3 full rows visible**, zero clipping).
- **Row Anatomy**:
  - **Tier S-Standard (`155dp <= width < 240dp`, e.g. `168dp`)**:
    - Inner width: `168 - 24 = 144dp`.
    - Left (`48dp`): Ticker (`13sp Bold`) + short truncated company (`10sp Regular`, `text.secondary`).
    - Middle (`34dp × 20dp`, `6dp` gaps): Mini intraday sparkline (`1.2dp` stroke + vertical gradient; dotted baseline omitted at `34dp` width to avoid clutter).
    - Right (`50dp`, right-aligned): Price (`12sp SemiBold`, `tnum`) over compact filled capsule (`48dp × 17dp`, `radius = 4dp`, `10.5sp SemiBold`, `-1.49%`).
  - **Tier S-Narrow (`width < 155dp`, e.g. Fold cover `5×6` at `132dp`)**:
    - Inner width: `132 - 20 = 112dp`.
    - **Sparkline hidden** to guarantee legibility and prevent text collision.
    - Left (`weight(1f)` ~ `54dp`): Ticker (`13sp Bold`) + truncated company (`10sp Regular`).
    - Right (`54dp`, right-aligned): Price (`12sp SemiBold`, `tnum`) over compact filled capsule (`50dp × 17dp`, `radius = 4dp`, `10.5sp SemiBold`, `-1.49%`).

### 3.2 `2×4` Widget (Medium: `4 cols × 2 rows`)
- **Container Padding**: `14dp` horizontal, `9dp` vertical (`12dp` horizontal, `8dp` vertical on narrow `< 290dp` Fold cover `5×6`).
- **Header**: **Omitted** (matches iOS Stocks Medium widget). During normal Regular hours, a scrollable bottom footer (`30dp`) shows `"Updated Mon 2:15 PM · Tap to refresh ↻"` (strictly `EEE h:mm a` in `Locale.US`).
- **Row Height & Visible Count**:
  - Standard (`height >= 156dp`, reference `162dp`): **`48dp` row height** -> `3 × 48dp = 144dp` + `18dp` padding = `162dp` (**3 full rows visible**, vertically scrolling through all watchlist symbols).
  - Compact height (`height < 156dp`, e.g. Fold cover `5×6` at `140dp`): **`42dp` row height** -> `3 × 42dp = 126dp` + `14dp` padding = `140dp` (**3 full rows visible**, zero clipping).
- **Row Anatomy (Reference `336dp`, inner width `308dp`)**:
  - **Left (`weight(1f)`, `~140dp`)**: Ticker (`14sp Bold`) + Company Name (`11sp Regular`, `text.secondary`, single-line ellipsis).
  - **Middle (`64dp × 26dp`, `10dp` gaps)**: Full intraday sparkline (`1.3dp` stroke, gradient fill `0.24 -> 0.00`, dotted `0.9dp` previous-close baseline when in range). Narrowed to `52dp × 24dp` when `width < 290dp`.
  - **Right (`76dp`, right-aligned)**: Price (`13sp SemiBold`, `tnum`) over filled percent capsule (`64dp × 19dp`, `radius = 5dp`, `11sp SemiBold`, `tnum`, white text).

### 3.3 `4×4` Widget (Large: `4 cols × 4 rows`)
- **Container Padding**: `14dp` horizontal, `10dp` top, `8dp` bottom.
- **Compact Header (`height = 28dp` + `0.5dp` divider + `3dp` bottom margin = `31.5dp`)**:
  - Left: `"Stocks"` (`15sp Bold`, `color.text.primary`) + **trade date** (`"Dec 7"` during active `OVERNIGHT` / `PRE_MARKET` / `REGULAR` / `AFTER_HOURS` / `PAUSED`; local calendar date during `WEEKEND` / `HOLIDAY` — `15sp SemiBold`, `color.text.secondary`, `6dp` gap, strictly `Locale.US`). Never show the prior evening's calendar date (`"Dec 6"`) while `Overnight` is live for `Dec 7`.
  - Right: Active session pill (`[☾ Overnight]` / `[☀ Pre-Market]` / `[◐ After Hours]` on `W4 >= 290dp`, icon-only `[☾]` on `W3 240–289dp`; `Paused` amber or `Closed` neutral tag when closed; hidden during normal `REGULAR`) + **weekday-qualified wall-clock timestamp** (`"Sun 10:48 PM"`, `10.5sp` Medium, `tnum`, `color.text.secondary`, strictly `EEE h:mm a` in `Locale.US`) + tap-to-refresh icon (`↻`, `16dp` icon inside `32dp` tap box).

---

## 3.4 US 23/5 Overnight, Pre-Market & After-Hours Widget Behavior (Round 3b / 3c Decisions)

### Decisions & Justification
- **Unambiguous Trade Date vs. Wall-Clock Time (`4×4` & `2×4`)**: Every widget clock timestamp includes its **calendar weekday (`EEE h:mm a`, e.g. `Sun 10:48 PM`)** in `Locale.US`, paired with an explicit trading-day qualifier (`☾ Mon Dec 7 trading day` on `4×4` footer; `☾ Mon Dec 7 day` on `2×4` footer) so `Dec 7` + `10:48 PM` can never be misread as Monday evening.
- **Unified Regular-Close Label (`Close · Fri Dec 4`) Across All Sizes**:
  - **`4×4`, `2×4`, and standard `2×2` (`W2 >= 155dp`)** all use the exact same unified label: **`Close · <EEE MMM d>`** (e.g., **`Close · Fri Dec 4`**) — replacing legacy mismatched `"Close: Fri Dec 4"`, `"Fri close"`, and `"Close · Dec 4"`.
  - **Ultra-narrow `2×2` Fold Cover (`W1 < 155dp`, e.g. `132dp` / `112dp` inner width)**: Documented shortest fallback drops `"Close · "` while preserving the full weekday + month + day: **`Fri Dec 4`** (`☾ Night` | `Fri Dec 4`). **`"Close · Fri 4"` is FORBIDDEN**, and dropping the weekday to `"Close · Dec 4"` is **FORBIDDEN** unless the weekday is already stated on the same line.
- **Regular `%` Capsule + Explicit Extended-Hours Readout**: Primary price, `%` capsule, and `1D` sparkline stay locked to the **official regular session** across all three widget sizes; `4×4` and `2×4` explicitly show the live extended price & `%` right inside each active row (`☾ Overnight 138.07 -0.53%`), while `2×2` pairs its compact `☾` tag with an always-visible tooltip-free bottom caption (`☾ Overnight` | `Close · Fri Dec 4`).
- **Mandatory `en-US` Locale**: All widget dates (`Dec 7`, `Close · Fri Dec 4`, `Fri Dec 4`) and times (`Sun 10:48 PM`) must format with `Locale.US`, never the device system locale.

### Per-Size Specification (Active Overnight / Pre-Market / After Hours)

| Widget Size | Top Header | Visible Rows & Row Height | Row Line 2 (Active Extended Quote) | Row Line 2 (No Extended Quote, e.g. `IBKR`/`SPCX`) | Fixed Bottom Caption Bar (`0.5dp` top rule, always visible during extended sessions) |
|---|---|---|---|---|---|
| **`4×4` Large** (`336×346dp`) | `Stocks  Dec 7` + `[☾ Overnight]` (`[☾]` on `W3`) + **`Sun 10:48 PM ↻`** | **6 rows** × `46.5dp` (`5` on tight Fold cover `5×6`) | **`☾ Overnight 138.07 -0.53%`** (`10sp` SemiBold `tnum`; `☾ Night` on `W3 < 290dp`; `☀ Pre` / `◐ Post` for pre/post) | Normal Company Name (`11sp` Regular) | `height = 16dp`: Left **`Close · Fri Dec 4`** (`9.5sp` Medium `text.secondary`) · Right **`☾ Mon Dec 7 trading day`** (`9.5sp` SemiBold indigo; `W3`: `☾ Mon Dec 7 day`) |
| **`2×4` Medium** (`336×162dp`) | *(Omitted — matches iOS Medium)* | **3 rows** × `42.5dp` (`38.5dp` on `H1 < 152dp`) | **`☾ Overnight 668.42 -0.14%`** (`10sp` SemiBold `tnum`; `☾ Night` on `W3`) | Normal Company Name (`11sp` Regular) | `height = 17dp`: Left **`☾ Mon Dec 7 day · Close · Fri Dec 4`** (`9.5sp` Medium; `W3`: `☾ Dec 7 day · Close · Fri Dec 4`; After Hours: `◐ Post · Close · Fri Dec 4`) · Right **`Sun 10:48 PM ↻`** (`9.5sp` Medium `tnum`, tap to refresh) |
| **`2×2` Small** (`168×162dp`) | *(Omitted — matches iOS Small)* | **3 rows** × `42dp` (`37.5dp` on `H1 < 152dp`) | Ticker + inline `8.5dp` indigo `☾` (`VOO ☾`, `QQQ ☾`) over truncated Company Name (`10sp`) | Ticker without `☾` (`IBKR`) over Company Name | `height = 18dp` (tooltip-free): Left **`☾ Overnight`** (`9sp` SemiBold indigo; falls back to **`☾ Night`** when date is wide e.g. `Wed Sep 30`) · Right **`Close · Fri Dec 4`** (`9sp` Medium `text.secondary`). **`W1 < 155dp` shortest fallback**: Left **`☾ Night`** · Right **`Fri Dec 4`** (weekday+month+day preserved). |

> **Closed / Paused / Early-Close Footer Short Forms**: During `PAUSED`, `HOLIDAY`, `WEEKEND_CLOSED`, and `EARLY_CLOSE`, use the exact Round 3c short forms in [sessions.md](sessions.md) §4.2–§4.3 (e.g. `4×4`: `Close · Mon Dec 7` \| `Tue Dec 8 starts 9 PM tonight`; `2×4`: `Paused · Starts 9 PM tonight` \| `Mon 8:30 PM ↻`, `Closed · Starts Sun 9 PM` \| `Sat 2:00 PM ↻`; `2×2`: `Paused · 9 PM` \| `Close · Mon Dec 7`, `Closed · Sun 9p` \| `Close · Fri Dec 4`, dropping `Close · ` only on `W1 < 155dp`). During normal `REGULAR` trading hours, omit the fixed bottom caption bar so `2×2`, `2×4`, and `4×4` use their full standard row heights (`46dp` / `48dp` / `49dp`).
- **Row Height & Visible Count**:
  - Reference (`336 × 346 dp`): Usable list height = `346 - 10 - 8 - 33 = 295dp` -> **`49dp` row height** -> **`6` full rows visible** (`6 × 49 = 294dp`: `VOO, QQQ, IBKR, NVDA, SPCX, AMD`), vertically scrolling smoothly through `AAPL, GOOG, AMZN, META, TSLA`.
  - Tight Fold cover `5×6` (`268 × 292 dp`): Usable list height = `292 - 48 = 244dp` -> **`48dp` row height** -> **`5` full rows visible** (`5 × 48 = 240dp`), zero partial-row clip.
  - Tall Fold inner (`368 × 420 dp`): Usable list height = `370dp` -> **`50dp` row height** -> **`7` full rows visible** (`350dp`) + natural scroll peek of row 8.
- **Row Anatomy**: Identical crisp 3-column layout to `2×4` (`14sp` Ticker, `11sp` Company, `64×26dp` Sparkline with dotted baseline, `13sp` Price, `64×19dp` Percent Capsule).

---

## 4. Size-Dependent Layout Breakpoints

Widget layouts switch dynamically using `AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH` / `MIN_HEIGHT` (and `OPTION_APPWIDGET_SIZES` on Android 12+ API 31+) inside `onAppWidgetOptionsChanged()`:

| Width Tier (`minWidthDp`) | Layout Columns | Sparkline | Capsule Width | Company Name |
|---|---|---|---|---|
| **W1: `< 155dp`** *(Fold cover `5×6` 2×2)* | 2-column (Left + Right) | Hidden | `50dp` (`10.5sp`) | Truncated (`10sp`) |
| **W2: `155dp – 239dp`** *(Phone & Fold inner 2×2)* | 3-column compact | `34 × 20 dp` (no baseline) | `48dp` (`10.5sp`) | Truncated (`10sp`) |
| **W3: `240dp – 289dp`** *(Fold cover `5×6` 2×4 & 4×4)* | 3-column medium | `52 × 24 dp` (with baseline) | `60dp` (`11sp`) | Truncated (`11sp`) |
| **W4: `>= 290dp`** *(Standard 2×4, 4×4, Fold inner)* | 3-column full | `64 × 26 dp` (with baseline) | `64dp` (`11sp`) | Full width (`11sp`, ellipsis) |

| Height Tier (`minHeightDp`) | Top Header | Row Height | Typical Visible Rows |
|---|---|---|---|
| **H1: `< 152dp`** *(Fold cover `5×6` 2-row)* | Hidden | `40–42dp` | `3` |
| **H2: `152dp – 239dp`** *(Standard 2-row)* | Hidden | `46–48dp` | `3–4` |
| **H3: `>= 240dp`** *(3-row / 4-row / tall 2×4)* | `28dp` compact `"Stocks Dec 6"` + `↻` | `48–50dp` | `5–8` |

---

## 5. Samsung One UI & Galaxy Z Fold Sizing Guide

Samsung One UI Launcher differs from stock Pixel Launcher in three ways that cause poorly designed widgets to clip or snap to the wrong grid size:
1. **Tighter horizontal margins & cell aspect ratios** on the narrow Galaxy Z Fold cover screen (`22:9`–`23.1:9`).
2. **Independent Cover vs. Inner screen home grids** (or "Cover screen mirroring" stretching a single layout onto a `~700dp` unfolded display, and rotating to landscape where cells become wide and short).
3. **Aggressive `minWidth`/`minHeight` enforcement** and **Widget Stack** eligibility (One UI refuses to stack or shrinks widgets unexpectedly if `minWidth` exceeds 2 cover-screen cells).

### 5.1 Assumed One UI Cell Size Budgets (Galaxy Z Fold 5 / 6 / 7 Class)

*Note: Exact pixel dimensions vary slightly by One UI grid setting (`4×5`, `4×6`, `5×6`), Display Zoom, and "Home screen layout" mode. These conservative engineering budgets represent the safe drawable bounding box inside One UI's outer widget padding.*

| Display & Orientation | One UI Grid | Assumed Cell (`W × H dp`) | `2×2` Bounds (`dp`) | `2×4` (`4w×2h`) Bounds (`dp`) | `4×4` Bounds (`dp`) | Active Breakpoints |
|---|---|---|---|---|---|---|
| **Z Fold Cover (Portrait)** | `4×5` (default) | `74 × 88` | `152 × 180` | `312 × 180` | `312 × 368` | 2×2: `W1/W2+H2` · 2×4: `W4+H2` · 4×4: `W4+H3` |
| **Z Fold Cover (Portrait)** | `5×6` (densest!) | `64 × 68` | `132 × 140` | `268 × 140` | `268 × 292` | 2×2: `W1+H1` · 2×4: `W3+H1` · 4×4: `W3+H3` |
| **Z Fold Inner (Portrait)** | 2-page `4×5` / `6×5` | `82 × 98` | `168 × 200` | `344 × 200` | `344 × 408` | 2×2: `W2+H2` · 2×4: `W4+H2` · 4×4: `W4+H3` |
| **Z Fold Inner (Landscape)** | 2-page `4×5` / `8×4` | `96 × 76` | `196 × 156` | `396 × 156` | `396 × 320` | 2×2: `W2+H2` · 2×4: `W4+H2` · 4×4: `W4+H3` |
| **Standard Phone (Ref)** | `4×5` / `5×5` | `80 × 78` | `168 × 162` | `336 × 162` | `336 × 346` | 2×2: `W2+H2` · 2×4: `W4+H2` · 4×4: `W4+H3` |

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
- Render each row's sparkline `Bitmap` at exact physical pixels (`dp × displayMetrics.density`, e.g. `64dp × 26dp` at `3x` = `192 × 78 px`, `ARGB_8888`, ~`60 KB`) inside `getViewAt()` using the same shared pure-Canvas `SparklineDrawer` utility used by the Compose app (single source of truth for stroke width, gradient alpha, and dotted previous-close baseline!).
- Pass the resolved width tier (`W1–W4`) via the `RemoteViewsService` intent `data` URI (e.g. `marketviewer://widget/$appWidgetId/$widthTier/$themeKey`) so One UI cleanly invalidates the `RemoteViewsFactory` cache whenever the widget crosses a breakpoint on Fold hinge transitions or theme changes.
- Always implement `getLoadingView()` with a matching height shimmer/placeholder XML row so scrolling fast never flashes default Android `"Loading..."` text.
- If the team later prefers Glance strictly for API 31+, cap sparkline bitmaps to `<= 120 × 48 px`, verify total serialized `RemoteCollectionItems` payload `< 400 KB`, and explicitly test scroll retention and Fold hinge transitions on Samsung One UI hardware.
