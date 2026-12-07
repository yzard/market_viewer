# Screen & Interaction Specification — `market_viewer`

Complete UI, layout, interaction, and state specification for `info.zhuoyin.marketviewer` (Android, Kotlin + Jetpack Compose). All visual tokens are defined in [tokens.md](tokens.md) and [tokens.json](tokens.json). The full Stock Detail & Candlestick (K-line) geometry and Yahoo v8 range/interval mapping are detailed in [detail.md](detail.md). US 23/5 trading sessions, holiday/early-close rules, chart shading, and refresh windows are specified in [sessions.md](sessions.md). Unfolded foldable & wide-window two-pane architecture is authored in [two-pane.md](two-pane.md). Home-screen widgets and Samsung One UI specs are covered separately in [widgets.md](widgets.md).

---

## 1. Visual Direction & Navigation Model

### 1.1 Aesthetic Reference
The primary screen faithfully reproduces the reference **iOS Stocks** aesthetic adapted natively for Android:
- **Dark theme (default reference)**: Pure `#000000` OLED canvas, crisp `#FFFFFF` typography, `#8E8E93` secondary text, `#262628` inset hairlines, vivid green/red intraday sparklines with soft vertical gradients, fixed-width right-aligned percent capsules, and a translucent frosted `"Business News"` sheet docked at the bottom.
- **Light theme**: Pure `#FFFFFF` list canvas (`#F2F2F7` grouped canvas for Settings), `#000000` primary text, `#6C6C70` WCAG-AA secondary text, `#E5E5EA` dividers, slightly deepened accessible green/red strokes and capsules, and a bright frosted white sheet with soft upward shadow.
- **System theme**: Follows Android `isSystemInDarkTheme()` dynamically without restarting the activity.

### 1.2 Navigation & State Preservation Contract
On compact screens (phones and folded Cover displays, `< 600dp` width or `< 480dp` height), the Stock List is the single root view and secondary flows open as **overlays or modal sheets** so closing them never discards scroll position or reloads the Stock List. On unfolded foldables and wide windows (`windowWidthDp >= 840dp` OR unfolded `>= 600dp` with `windowHeightDp >= 480dp`, both **portrait** and **landscape** — see [two-pane.md](two-pane.md)), the root switches to a **persistent Two-Pane layout** (Watchlist sidebar on the left + Stock Detail on the right) while Search, Settings, and Business News present as centered modal overlays returning cleanly to Two-Pane:

| Entry Point | Destination | Presentation (Single-Pane / Two-Pane) | Return Behavior |
|---|---|---|---|
| Tap any Stock List row | **Stock Detail (Candlestick)** | **Single-Pane**: Full-screen overlay (Back label `"Stocks"`). **Two-Pane**: Updates **Right Detail Pane** in-place immediately (no Back button; selected sidebar row highlights) | Single-pane restores exact Stock List scroll position without reloading; Two-Pane keeps both panes live and syncs Watchlist membership immediately |
| Tap any Search result / Suggested row body | **Stock Detail (Candlestick)** | **Single-Pane**: Full-screen overlay (Back label `"Search"`). **Two-Pane**: Dismisses Search modal and displays ticker directly in the **Right Detail Pane** (with `+ Watchlist` pill if not saved) | Single-pane returns to Search preserving query & results; Two-Pane keeps both panes live without resetting sidebar scroll |
| Top-right Search icon | **Search & Add Ticker** | **Single-Pane**: Full-screen modal overlay. **Two-Pane**: Centered modal card (`maxWidth = 560dp`, `r = 20dp`) over dimmed scrim | Restores exact Stock List / Two-Pane state without reloading; newly added tickers append smoothly |
| Top-right `•••` -> `Edit Watchlist` *(or long-press any row)* | **Edit Watchlist (Reorder & Remove)** | **Single-Pane**: In-place mode transition on Stock List. **Two-Pane**: In-place mode transition **inside the left sidebar only** — **Right Detail Pane stays live & visible** (unless that ticker is deleted, which advances to the adjacent ticker) | Tapping `Done` (or system Back) returns immediately to viewing mode at exact same scroll offset; order is already persisted to DataStore and broadcast to all widgets |
| Top-right `•••` -> `Settings` | **Settings** | **Single-Pane**: Full-screen overlay sheet. **Two-Pane**: Centered modal card (`maxWidth = 540dp`, `r = 20dp`) keeping strict one-option-per-row layout | Applies theme, color inversion, and refresh interval live across app and widgets; closing returns directly to Two-Pane |
| Bottom `"Business News"` sheet / sidebar dock | **News List** | **Single-Pane**: Expandable `ModalBottomSheet` (`96dp` dock <-> `88%` sheet). **Two-Pane**: Compact `72dp` frosted dock at bottom of left sidebar expanding to centered modal sheet (`maxWidth = 600dp`, `88%` height) | Dragging down or pressing Back docks sheet back cleanly without disturbing either pane |
| Tap news article row | **Article Detail** | **Chrome Custom Tab** (`CustomTabsIntent`, themed to active dark/light palette); fallback to `Intent.ACTION_VIEW` | Closing Custom Tab returns to expanded News sheet at exact scroll position |

---

## 2. Screen 1: Stock List (Main Screen)

Mockups: [list-dark.html](mockups/list-dark.html) · [list-light.html](mockups/list-light.html) · [list-overnight-dark.html](mockups/list-overnight-dark.html) · [list-overnight-light.html](mockups/list-overnight-light.html)

### 2.1 Vertical Page Structure (Reference Phone: `393 × 852 dp`)
1. **System Status Bar**: Edge-to-edge transparent (`WindowInsets.statusBars`), light icons in dark theme, dark icons in light theme.
2. **Large Editorial Header** (`paddingHorizontal = 16dp`, `paddingTop = 8dp`, `paddingBottom = 12dp`):
   - **Left column**:
     - Line 1: `"Stocks"` — `type.displayTitle` (`34sp`, Bold `700`, `color.text.primary`)
     - Line 2: Current local calendar date formatted strictly in **`en-US` (`Locale.US`, pattern `"MMMM d"`)**, e.g. **`"December 6"`** — **never** `Locale.getDefault()` / system locale (never `"十二月 6"` on `zh-CN` devices) — keeping exact iOS Stocks typography (`type.displayDate`: `34sp`, SemiBold `600`, `color.text.secondary`, `marginTop = -2dp` tight optical lockup)
   - **Top-right Action Pill** (`align = TopEnd`, `marginTop = 4dp`):
     - Stadium container: `width = 84dp`, `height = 36dp`, `radius = 18dp`, fill `color.bg.surfaceElevated` (`#2C2C2E` dark / `#E5E5EA` light), `0.5dp` hairline border.
     - Two side-by-side icon buttons (each `40dp` wide visually, expanded to `48dp` minimum accessible touch height):
       - **More (`•••`)**: Horizontal 3-dot icon (`20dp`, `color.icon.primary`). Opens anchored iOS-style dropdown menu (`width = 216dp`, `radius = 14dp`, `color.edit.menuBg`, `0.5dp` `color.edit.menuBorder`, `elevation = 12dp`; see [list-edit-menu.html](mockups/list-edit-menu.html)):
         1. `Edit Watchlist` (leading `18dp` reorder/pencil icon; enters in-place Reorder & Remove mode)
         2. `Refresh Now` (leading `18dp` refresh icon + subtle muted last-updated timestamp, e.g. `10:48 PM`)
         3. `Settings` (leading `18dp` gear icon)
       - **Search**: Magnifier icon (`18dp`, `color.icon.primary`). Opens **Search & Add Ticker** overlay.
   - **Compact Scrolled Header**: When the user scrolls past the large `"Stocks / December 6"` block (`> 68dp`), a compact `52dp` translucent top bar cross-fades in with centered `"Stocks"` (`17sp Bold`) and keeps the top-right `••• / Search` pill pinned and reachable.
3. **23/5 Session Status Strip & Optional Inline Error/Offline Strip**:
   - **Session Status Strip** (`paddingHorizontal = 16dp`, `marginBottom = 6dp`, hidden during normal Regular trading hours): Compact 2-line strip (`height = 38dp` during active extended sessions; `26dp` during closed/paused):
     - **Line 1**: Active off-hours session chip (`[☾ Overnight]`, `[☀ Pre-Market]`, `[◐ After Hours]`, `[Paused]`, `[Market closed]`, or `[Early close 1:00 PM]`) + **unambiguous trade-date & weekday wall-clock string** (`Mon Dec 7 trading day · Sun 10:48 PM EST`; compact `< 360dp`: `Mon Dec 7 trading day · Sun 10:48 PM` — unified on `trading day` in v0.1.8, never unqualified `"Mon Dec 7 · 10:48 PM EST"` or `"Mon Dec 7 day"`; `zh-CN`: `12月7日 周一交易日 · 周日 22:48 美东时间`). Closed/paused states use the unambiguous reopen matrix (`Paused · Tue Dec 8 trading day starts 9:00 PM tonight · Mon 8:30 PM EST`, `Holiday · Tue Jan 19 trading day starts 9:00 PM tonight · Mon 2:00 PM EST`; see [sessions.md](sessions.md) §4.2–§4.5).
     - **Line 2** *(during active extended sessions)*: **`Capsules: Close · Fri Dec 4`** (`11sp` Medium, `color.text.tertiary`, unified with the `Close · Fri Dec 4` widget label).
   - **Offline / Error Strip** (hidden during normal healthy state): Renders below the header only when offline/stale (`"Offline · Updated 14m ago"`) or during a fetch failure.
4. **Watchlist `LazyColumn`**:
   - Bottom `contentPadding = 112dp + navigationBars` so the final row (`TSLA`) scrolls cleanly above the docked `"Business News"` sheet.
   - Supports **Pull-to-Refresh** (`PullToRefreshBox`) which triggers an immediate manual quote + chart + news fetch regardless of the configured refresh interval.
5. **Docked `"Business News"` Frosted Sheet** (pinned to bottom edge):
   - Collapsed height: `96dp` + `WindowInsets.navigationBars`.
   - Top corners: `24dp` (`RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)`).
   - Surface: `color.bg.sheetFrosted` with `24dp` backdrop blur on API 31+ (`color.bg.sheetFallback` on API 26–30), `0.5dp` top specular highlight (`color.sheet.topHighlight`).
   - Top drag grabber: centered `36dp × 5dp` pill (`color.sheet.grabber`, `marginTop = 8dp`).
   - Header row (`paddingHorizontal = 16dp`, `paddingTop = 8dp`):
     - Left: `"Business News"` (`22sp Bold`, `color.text.primary`) over `"From Yahoo Finance"` (`13sp Medium`, `color.text.secondary`, `marginTop = 2dp`).
     - Right: `"yahoo!finance"` typographic wordmark (`yahoo!` in `14sp ExtraBold` `color.brand.yahoo`, `finance` in `14sp Medium` `color.text.secondary`, vertically aligned to header baseline).

### 2.2 Watchlist Row Anatomy (`height = 68dp`)

```text
|<-- 16dp -->|<--------- weight(1f) --------->|<12dp>|<- 76dp ->|<12dp>|<-- 88dp -->|<- 16dp ->|
|            | VOO (17sp Bold)                |      |  /\  /   |      |     669.37 |          |
|            | Vanguard S&P 500 ETF (13sp)    |      | /..\/... |      | [ -1.49% ] |          |
|            |---------------------------------------------------------------------------------|
             ^ 0.5dp hairline divider inset 16dp from left edge, extending to right edge
```

- **Left Column (`weight(1f)`, `minWidth = 104dp`)**:
  - **Ticker Row**: `type.rowTicker` (`17sp Bold`), single line, `color.text.primary`.
  - **Company Name**: `type.rowCompany` (`13sp Regular`), `marginTop = 2dp`, `color.text.secondary`, `maxLines = 1`, `TextOverflow.Ellipsis`.
- **Extended-Hours Sub-Line (Active `OVERNIGHT` / `PRE_MARKET` / `AFTER_HOURS`, rows with live extended quote only)**:
  - Primary price, `%` capsule, and sparkline remain locked to the **official regular session** (zero sparkline/capsule contradiction).
  - Instead of an ambiguous lone moon icon, active extended rows expand cleanly from `68dp` to **`74dp`** (`size.stockRowExtendedHeight`) to include a crisp `16dp` bottom sub-row (`marginTop = 3dp`, `type.rowExtendedSub` `11sp` SemiBold `tnum`):
    - **Left**: Session glyph (`10dp`) + label (`☾ Overnight` indigo, `☀ Pre-Market` cyan, or `◐ After Hours` violet).
    - **Right** (aligned directly beneath the regular price & `%` capsule): Extended price (`color.text.primary`, e.g. `138.07`) + `6dp` gap + extended `%` delta (`color.market.<resolved>.text`, e.g. `-0.53%`, honoring `invertGainLoss`).
  - Rows without an active extended quote (`IBKR`, `SPCX`) stay `64–68dp` with no sub-row (full specification & justification in [sessions.md](sessions.md) §6).
- **Middle Column — Intraday Sparkline (`76dp × 34dp`, `64dp × 34dp` when screen width `< 360dp`)**:
  - Intraday `5m` series (`range=1d&interval=5m`) normalized vertically with `3dp` top/bottom padding.
  - Stroke: `1.5dp`, `StrokeCap.Round`, `StrokeJoin.Round`, colored by semantic market ramp (green/red, swapped when `invertGainLoss = true`).
  - Vertical gradient fill under the polyline: `alpha 0.26 -> 0.00` (dark) / `0.20 -> 0.00` (light).
  - Dotted previous-close baseline: `1.0dp`, `dash = 1.5dp`, `gap = 2.5dp`, `color.sparkline.baseline`. Rendered when `previousClose` lies within the plotted vertical range (creating the authentic iOS Stocks appearance where rows crossing or near previous close show the dotted baseline).
- **Right Column — Price & Percent Capsule (`width = 88dp`, right-aligned)**:
  - **Last Price**: `type.rowPrice` (`16sp SemiBold`, `tnum`), `color.text.primary`, formatted to 2 decimal places (`669.37`; 4 decimals if price `< 1.00`).
  - **Percent Capsule**: `marginTop = 4dp`, fixed `width = 74dp`, `height = 24dp`, `cornerRadius = 6dp`, fill `capsuleBg`. Text right-aligned with `6dp` horizontal inner padding, `type.rowPercent` (`13sp SemiBold`, `tnum`, `color.text.onCapsule`), always showing explicit sign (`+2.76%`, `-1.49%`, `0.00%`).
- **Hairline Divider**: `0.5dp` height, `color.divider.hairline`, inset `16dp` from start (`start = 16dp, end = 0dp`). Omitted after the final row.
- **Row Tap Interaction**: Tapping any watchlist row (including unavailable tickers like `SPCX`) opens the **Stock Detail** candlestick screen for that symbol (Back label `"Stocks"`). Tapping directly on the right `74×24dp` percent capsule may optionally toggle between **% Change** (`-1.49%`) and **Point Change** (`-10.12`) across all rows without navigating; tapping anywhere else on the row always navigates to Stock Detail. Unavailable rows (`SPCX`) open Stock Detail in its clean unavailable-chart state (see [detail.md](detail.md) §4).

### 2.3 Default Watchlist Order
Initial seed order on first launch (must match the brief verbatim):
1. `VOO` — Vanguard S&P 500 ETF
2. `QQQ` — Invesco QQQ Trust
3. `IBKR` — Interactive Brokers Group, Inc.
4. `NVDA` — NVIDIA Corporation
5. `SPCX` — Space Exploration Technologies *(unavailable-quote placeholder)*
6. `AMD` — Advanced Micro Devices, Inc.
7. `AAPL` — Apple Inc.
8. `GOOG` — Alphabet Inc.
9. `AMZN` — Amazon.com, Inc.
10. `META` — Meta Platforms, Inc.
11. `TSLA` — Tesla, Inc.

### 2.4 Responsive Behavior (Samsung Galaxy Z Fold & Wide Windows)
Full specification & exact measurements: [two-pane.md](two-pane.md) · Mockups: [cover-single-pane-dark.html](mockups/cover-single-pane-dark.html) · [two-pane-inner-portrait-dark.html](mockups/two-pane-inner-portrait-dark.html) · [two-pane-inner-landscape-dark.html](mockups/two-pane-inner-landscape-dark.html)

- **Fold Cover Screen / Compact Phone (`< 600dp` width or `< 480dp` height — Single-Pane)**:
  - Retains the single-pane Watchlist → full-screen Stock Detail (with `< Stocks` Back) flow.
  - On narrow cover widths (`~320–359 dp`, e.g. `345 × 844 dp`): sparkline narrows from `76dp` to `60dp`, column gaps tighten from `12dp` to `8dp`, percent capsule narrows to `68dp`, preserving at least `118dp` for Ticker + Company Name with zero clipping.
- **Unfolded Fold Inner Screen (Portrait AND Landscape) & Wide Windows (`>= 840dp` OR unfolded `>= 600dp` with `height >= 480dp` — Two-Pane)**:
  - **Always Two-Pane in both inner portrait and inner landscape** (never falls back to a single stacked list just because inner screen height exceeds width). Driven strictly by window metrics + `WindowInfoTracker` `FoldingFeature`, never device-model hardcodes.
  - **Left Sidebar (Watchlist)**: Fixed sidebar (`264dp` at `600–699dp`, `304dp` at `700–839dp`, **`324dp`** at `840–1023dp` inner portrait, **`360dp`** at `>= 1024dp` inner landscape/tablet) on `color.twoPane.sidebarBg` (`#0E0E10` dark / `#F5F5F7` light), separated by a full-height `1dp` vertical divider (`color.twoPane.paneDivider`). Active row renders as a rounded `12dp` highlight card (`color.twoPane.rowSelectedBg`) with a `3dp × 28dp` leading `color.accent.interactive` accent bar.
  - **Right Pane (Stock Detail)**: Displays the selected ticker's complete candlestick chart, session status, and Key Statistics on pure `color.bg.canvas` (`#000000` / `#FFFFFF`) with no Back button. Defaults to `lastOpenedSymbol` (if in watchlist) or `watchlist.first()` so the right pane is **never blank**.
  - **Docked News Bar**: Compact `72dp` frosted `"Business News"` bar docks inside the bottom of the left sidebar and expands into a centered `maxWidth = 600dp` modal sheet overlay.

---

## 3. Screen 2: Search & Add Ticker

Mockup: [search.html](mockups/search.html)

### 3.1 Layout & Hierarchy
- **Top Search Bar** (`paddingHorizontal = 16dp`, `paddingTop = 12dp`, `paddingBottom = 12dp`):
  - Rounded input container (`height = 40dp`, `radius = 10dp`, `color.bg.surfaceElevated`), leading magnifier icon (`18dp`, `color.text.secondary`), auto-focused `BasicTextField` with placeholder `"Search symbols or companies"`, trailing circular clear (`×`) button when query is non-empty.
  - Right trailing `"Cancel"` text button (`16sp Medium`, `color.accent.interactive`, `48dp` touch target) — dismisses overlay and returns to Stock List without reloading.
- **Empty Query State** (before typing):
  - Section header `"SUGGESTED TICKERS"` or `"RECENT SEARCHES"` (`type.sectionHeader`).
  - Quick suggestion rows (`SPY`, `MSFT`, `BRK-B`, `AVGO`, `NFLX`, `BTC-USD`) with `+` action so users can add popular symbols in one tap.
- **Active Query State** (debounced `300ms` via Yahoo v1 search API):
  - Compact indeterminate linear progress bar (`2dp`, `color.accent.interactive`) below search bar while fetching.
  - Each result row (`minHeight = 64dp`, `paddingHorizontal = 16dp`, `0.5dp` inset divider):
    - **Left (`weight(1f)`)**:
      - Top line: Bold ticker (`17sp Bold`, `color.text.primary`) + subtle exchange/type tag (`NASDAQ · EQUITY`, `11sp Medium`, `color.text.secondary`).
      - Bottom line: Company name (`13sp Regular`, `color.text.secondary`, single line ellipsis).
    - **Right Action**:
      - If **not** in watchlist: circular `+` button (`30dp` visual circle inside `48dp` touch target, fill `color.accent.interactive`, white `+` icon).
      - If **already** in watchlist: subtle checkmark badge `"Added"` (`color.text.secondary` + green/accent check icon; tapping does not duplicate, optional tap to confirm or ignore).
- **Custom / Unlisted Symbol Fallback**:
  - If Yahoo search returns 0 results for a valid-looking uppercase symbol (e.g. `SPCX` or `MYCO`, `1–10` alphanumeric/dot/dash chars), display a fallback row: `"Add \"SPCX\" anyway"` with subtitle `"No Yahoo Finance quote found — will display placeholder state"` and a trailing `+` button.
- **Row Navigation & Feedback on Add**:
  - **Tapping the row body** (ticker/company area on any Search result or Suggested row) opens the **Stock Detail** screen for that ticker (with Back label `"Search"` and `+ Watchlist` / `✓ Watchlist` toggle). Navigating back restores the Search overlay with the query and results intact.
  - **Tapping the trailing `+` button** (`48dp` target) adds the ticker directly without leaving Search: the button animates immediately from `+` to the green `"Added"` pill, and shows the `"Added <SYMBOL> to your watchlist"` snackbar with `[View]` action (per [round2-conformance.md](round2-conformance.md) §3).
  - User may add multiple tickers or inspect details before tapping `"Cancel"` / `"Done"` or swiping Back.

---

## 4. Screen 3: Edit Watchlist — Reorder & Remove (v0.1.5)

Mockups: [list-edit-dark.html](mockups/list-edit-dark.html) · [list-edit-light.html](mockups/list-edit-light.html) · [list-edit-menu.html](mockups/list-edit-menu.html)

Two complementary management paths modeled directly on **iOS Stocks**: fast swipe-to-delete directly on the viewing list, and dedicated **Edit Watchlist** mode for drag-and-drop reordering and bulk removal. Adding tickers continues via the top-right **Search (`🔍`)** overlay (newly added tickers append to the end of the ordered watchlist).

### 4.1 Swipe-to-Delete (Directly on Stock List)
- Right-to-left `SwipeToDismissBox` on any watchlist row (active in normal viewing mode; disabled while in Edit mode so drag gestures never conflict).
- **Reveal background**: Solid `color.accent.destructive` (`#FF453A` dark / `#D70015` light) with right-aligned white Trash icon + `"Delete"` label (`14sp SemiBold`).
- **Threshold**: `40%` row width swipe triggers removal (with light haptic tick on threshold cross).
- **Undo**: Immediately removes row with smooth height collapse (`220ms`), commits the updated ordered list to DataStore + widgets, and displays an Undo Snackbar (`"Removed AMD" [Undo]`, `4s` duration) positioned `12dp` above the collapsed Business News sheet.

### 4.2 Entering Edit Watchlist Mode (In-Place Mode Transition)
- **Primary entry**: Top-right `•••` pill button → anchored overflow menu (`216dp` wide, `radius = 14dp`) → **`Edit Watchlist`** ([list-edit-menu.html](mockups/list-edit-menu.html)).
- **Power-user shortcut**: Long-pressing (`>= 400ms`, light haptic tick) any Stock List row in viewing mode may optionally transition straight into Edit mode with that row lifted and ready to drag.
- **Zero-reload state preservation**: Entering and exiting Edit mode is an **in-place UI mode transition** on the Stock List (`180ms` crossfade; never pushes a separate route or reloads quotes). The docked `"Business News"` bottom sheet (or sidebar dock in Two-Pane) smoothly slides down out of the way (`220ms`) so users can drag tickers across the full viewport height down to the bottom of the watchlist. In **Two-Pane mode** ([two-pane-edit-dark.html](mockups/two-pane-edit-dark.html)), only the left sidebar enters Edit mode while the **Right Detail Pane stays live and visible**; dragging rows (including the currently selected row) never reloads or blanks Detail, and deleting the selected ticker smoothly advances Detail to the adjacent remaining ticker.

### 4.3 Edit Mode Top Bar & Exit Behavior
- **Header (`paddingHorizontal = 16dp`, `paddingTop = 10dp`, `paddingBottom = 10dp`, `minHeight = 56dp`)**:
  - **Left**: `"Edit Watchlist"` (`type.screenTitle`: `20sp Bold`, `color.text.primary`) with a concise muted subtitle directly below (`"Drag to reorder · Tap − to remove"`, `12sp Regular`, `color.text.secondary`, `marginTop = 2dp`).
  - **Right**: Primary **`Done`** pill button (`height = 34dp` visual pill inside `48dp` minimum vertical touch target, `minWidth = 68dp`, `paddingHorizontal = 16dp`, `radius = 17dp`, fill `color.accent.interactive` `#0A84FF` dark / `#007AFF` light, `#FFFFFF` `14sp SemiBold` label).
- **Live-Commit + `Done` (No `Cancel` Clutter)**:
  - Every reorder drop and removal commits immediately to local storage so progress is never lost if the user switches apps or presses system Back.
  - Tapping **`Done`** (or invoking the system Back gesture) exits Edit mode immediately back to the viewing Stock List at the exact same scroll position.
  - Accidental deletions are protected by the instant `4s` Undo snackbar (`"Removed SPCX" [Undo]`); a subtle **`Restore Default List`** text button (`48dp` touch target, `color.accent.interactive`) sits in the scrollable list footer below the last ticker, opening a confirmation dialog (`"Restore default 11 tickers? Your current list order will be replaced." [Cancel] [Restore]`).

### 4.4 Edit Row Anatomy (`height = 58dp`)

```text
|<-- 16dp -->|<- 22dp ->|<14dp>|<----------- weight(1f) ----------->|<12dp>|<- 20dp ->|<- 16dp ->|
|            |   ( − )  |      | VOO (17sp Bold)                    |      |    ≡     |          |
|            |  [48dp]  |      | Vanguard S&P 500 ETF (13sp)        |      |  [48dp]  |          |
|            |                 |-----------------------------------------------------------------|
                               ^ 0.5dp hairline divider inset 52dp from left edge
```

- **Row Height**: **`58dp`** (`size.editRowHeight`). Sparkline, price, `%` capsule, and extended-hours sub-row are hidden in Edit mode to reduce visual clutter and keep reorder targets clean and scannable.
- **Leading Remove Button (`22dp` circle inside `48dp × 48dp` touch target)**:
  - Solid `color.accent.destructive` (`#FF453A` dark / `#D70015` light) circle with centered horizontal white minus bar (`11dp × 2dp`, `radius = 1dp`).
  - Single tap removes the ticker immediately with `220ms` collapse animation + `"Removed <SYMBOL>" [Undo]` snackbar (`4s`).
- **Center Identity Column (`weight(1f)`, `minWidth = 120dp`)**:
  - Ticker (`17sp Bold`, `color.text.primary`) + Company Name (`13sp Regular`, `color.text.secondary`, `marginTop = 1.5dp`, single-line ellipsis).
- **Trailing Drag Handle (`20dp × 14dp` 3-bar `≡` grip inside `48dp × 48dp` touch target)**:
  - Three rounded horizontal bars: each `18dp` wide × `2dp` thick (`radius = 1dp`), spaced on a `5dp` vertical pitch (`y = 2dp, 7dp, 12dp` inside the `14dp` box).
  - Color: `color.edit.dragHandle` (`#636366` dark / `#AEAEB2` light) at rest; brightens to `color.edit.dragHandleActive` (`#FFFFFF` dark / `#1C1C1E` light) while dragging.
  - **Touch-down on `≡` begins dragging immediately** (zero long-press wait); **long-press (`>= 300ms`) anywhere on the row body** also initiates dragging.

### 4.5 Drag-and-Drop Feedback, Auto-Scroll & Accessibility
- **Mid-Drag Elevated Row State**:
  - Surface lifts to `color.edit.dragRowBg` (`#2C2C2E` dark / `#FFFFFF` light) with `0.5dp` `color.edit.dragRowBorder`, `radius = 12dp` (`radius.editRowDragged`), `8dp` horizontal inset, `elevation = 8dp` shadow, and subtle `1.015×` lift scale (`150ms` spring; disabled under reduced motion).
  - Adjacent rows animate smoothly (`180ms` spring) to open a clean drop slot gap (`color.bg.canvas`) beneath the lifted card.
  - Haptics: `LongPress` tick on pickup, crisp light tick on each crossed row boundary, soft confirmation tick on drop.
- **Edge Auto-Scroll**: Dragging within `56dp` of the top or bottom edge of the `LazyColumn` smoothly auto-scrolls the watchlist so moving a symbol from #11 to #1 is seamless in a single gesture.
- **TalkBack Accessibility**: Each Edit row exposes custom accessibility actions (**`Move up`**, **`Move down`**, **`Move to top`**, **`Remove <SYMBOL>`**) so assistive technology users can reorder and edit the full watchlist without drag gestures.

### 4.6 Persistence & Widget Order Synchronization (Ordered List of Symbols)
- **Ordered list of symbols in DataStore**: The watchlist is persisted in DataStore strictly as an **ordered list of symbols** (e.g. `["VOO", "NVDA", "QQQ", "IBKR", ...]`, never an unordered `Set<String>` and never alphabetically re-sorted), surviving app restarts, process death, and device reboots.
- **Single source of truth across App & Widgets**: The exact same ordered list drives the main **Stock List** AND all home-screen widgets (**`2×2`**, **`2×4`**, **`4×4`**). Every drag drop or deletion immediately persists the new order to DataStore and dispatches a widget refresh (`notifyAppWidgetViewDataChanged`) so home-screen widgets update in sync right away.

---

## 5. Screen 4: Settings

Mockups (v0.1.7 unified dropdowns): [settings-dropdowns-dark.html](mockups/settings-dropdowns-dark.html) · [settings-dropdowns-light.html](mockups/settings-dropdowns-light.html) · [settings-theme-menu-dark.html](mockups/settings-theme-menu-dark.html) · [settings-theme-menu-light.html](mockups/settings-theme-menu-light.html) *(widget-refresh menu: [settings-widget-interval-menu-dark.html](mockups/settings-widget-interval-menu-dark.html); legacy v0.1.1–v0.1.6 archive: [settings-dark.html](mockups/settings-dark.html) · [settings-light.html](mockups/settings-light.html))*

### 5.1 Unified Dropdown Rows & Grouped Inset Cards (Updated in v0.1.7)
Every setting occupies a full-width row (`minHeight = 56dp` for dropdown rows, `minHeight = 64dp` for toggles) inside iOS-style rounded grouped inset cards (`radius = 14dp`, `color.bg.surface`, `0.5dp` subtle card border) over `color.bg.groupedCanvas` (`#000000` dark / `#F2F2F7` light). Starting in **v0.1.7** ([round6-v017.md](round6-v017.md) §7), **every pick-one setting** (`Widget refresh interval`, `Theme`, and `Language`) uses the **same single-row dropdown control** (`SettingsDropdownRow`: left `16sp` label, right `15sp` current value + `12×14dp` up/down chevron in `color.text.secondary`, shifting to `color.accent.interactive` while its `DropdownMenu` is open; selecting any item applies immediately and dismisses). Toggles stay toggles.

- **Top App Bar (`56dp`)**: Leading back chevron (`48dp` touch target), title `"Settings"` / `"设置"` (`20sp Bold`, `color.text.primary`).
- **Section 1: `WIDGET REFRESH` / `小组件刷新`** (`type.sectionHeader`, `paddingTop = 4dp`, `paddingBottom = 8dp`; see [refresh-v016.md](refresh-v016.md) §1):
  - Single-row dropdown card: **`Widget refresh interval`** (`小组件刷新频率`) with current value + chevron on the right (default `15 minutes` / `15 分钟`).
  - Opens a `248dp`-wide right-aligned `DropdownMenu` with 6 options (`1 minute`, `5 minutes`, `15 minutes` *(default)*, `30 minutes`, `1 hour`, `Manual only`) and compact secondary scheduling hints; selected item shows `10%` accent tint + trailing `18dp` checkmark.
  - **Section Footer Copy** (`12sp Regular`, LH `16sp`, `color.text.secondary`, `paddingHorizontal = 12dp`, `paddingTop = 8dp`):
    `"In-app quotes update live while open. This interval controls home-screen widgets only. 1- and 5-minute alarms follow trading hours (5 min overnight) and may be deferred by Android Doze."`
- **Section 2: `COLORS` / `颜色`** (`paddingTop = 20dp`):
  - Single full-width toggle row (`minHeight = 64dp`):
    - Left: `"Invert Gain / Loss Colors"` (`16sp Regular`, `color.text.primary`) + subtitle `"Show gains in red and losses in green"` (`13sp Regular`, `color.text.secondary`) + live inline swatch preview (`+2.76%` pill and `-1.49%` pill that flip immediately when toggled).
    - Right: Material 3 / iOS-style `Switch` (`48dp` touch target).
- **Section 3: `DISPLAY & LANGUAGE` / `显示与语言`** (`paddingTop = 20dp`; see [round6-v017.md](round6-v017.md) §7 & [language.md](language.md) §1):
  - 2-row grouped inset card separated by a `0.5dp` hairline divider inset `16dp` from start edge, reusing the exact `SettingsDropdownRow` control (`220dp` right-aligned `DropdownMenu`, `minHeight = 46dp` items, `10%` accent tint + trailing `18dp` checkmark on selected item):
    1. **`Theme` / `外观主题`**: options `Light` (`浅色`), `Dark` (`深色`), `Follow System` (`跟随系统`, *default*).
    2. **`Language` / `语言`**: options `Follow System` (`跟随系统`, *default*), `English`, `简体中文` (autonyms preserved across all UI languages).
- **Global Footer Note** (`paddingHorizontal = 12dp`, `marginTop = 16dp`, centered):
  - `"All settings apply immediately to both the app and your home-screen widgets."`

### 5.2 Refresh Cadence Technical Trade-Off (Design-to-Engineering Contract)
Because Android `WorkManager` enforces `PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS = 15 minutes`, the UI clearly distinguishes the three refresh tiers:
- **1 min / 5 min**: While the app is in the foreground, an in-app coroutine ticker refreshes quotes smoothly at the exact interval during **open US 23/5 sessions** (`Pre-Market`, `Regular`, `After Hours`, and `Overnight` quote-only once completed `1D` chart is cached). For home-screen widgets in the background, the app schedules `AlarmManager` (coalescing `1m` → `5m` during `Overnight` `9:00 PM – 4:00 AM ET` to save battery) and automatically suspends rapid polling during the `8:00–9:00 PM ET` Mon–Thu daily pause, weekends, and US holidays (waking at the `9:00 PM ET` open). See [sessions.md](sessions.md) §7 for the full scheduling matrix.
- **15 min / 30 min / 1 h**: Uses battery-friendly `WorkManager` `PeriodicWorkRequest` with `NetworkType.CONNECTED` constraint (skips redundant chart calls during closed windows).
- **Manual only**: Cancels all background schedules; updates only via pull-to-refresh, `••• -> Refresh Now`, or tapping the widget refresh icon (manual refresh always works in every session state).

---

## 6. Screen 5: Business News (Sheet List & Article Detail)

Mockup: [news.html](mockups/news.html)

### 6.1 Collapsed Dock (on Stock List)
- Anchored bottom frosted sheet (`96dp` + nav bar inset), showing drag grabber, `"Business News"`, `"From Yahoo Finance"`, and `"yahoo!finance"` wordmark.
- Tapping anywhere on the dock header or dragging upward expands the sheet smoothly (`280ms` spring).

### 6.2 Expanded News Sheet (`~88%` viewport height)
- Backdrop behind top gap (`~12%` height) dims with `color.bg.scrim`; tapping scrim or dragging down collapses the sheet.
- **Sticky Sheet Header**:
  - Top grabber (`36dp × 5dp`)
  - Title row: `"Business News"` (`22sp Bold`) + `"From Yahoo Finance"` (`13sp Medium`) on left; `"yahoo!finance"` wordmark + compact close (`×`) circle button (`30dp` visual inside `48dp` target) on right.
  - Optional horizontal ticker filter chip strip (`All`, `VOO`, `NVDA`, `AAPL`, `TSLA`, …) using `height = 28dp`, `radius = 14dp` chips (`color.bg.surfaceElevated`, active `color.text.primary` fill with inverted text).
  - `0.5dp` full-width hairline divider below header.
- **Article List Row (`paddingHorizontal = 16dp`, `paddingVertical = 14dp`, `0.5dp` inset divider)**:
  - Horizontal flex row (`gap = 12dp`):
    - **Left text column (`weight(1f)`)**:
      - Meta line: Publisher name (`12sp SemiBold`, `color.text.secondary`, e.g. `Reuters`) + `" · "` + relative time (`12sp Regular`, `color.text.secondary`, e.g. `18m ago`).
      - Headline: `type.newsHeadline` (`16sp SemiBold`, `color.text.primary`, `maxLines = 3`, `TextOverflow.Ellipsis`, `marginTop = 4dp`).
      - Related ticker chips (optional, max 2 per article): compact `20dp`-tall `radius = 5dp` pills (`NVDA +2.76%`) tinted subtly with semantic market color so readers spot watchlist relevance immediately.
    - **Right thumbnail (conditional)**: `76dp × 76dp`, `radius = 10dp`, `ContentScale.Crop`, `color.bg.surfaceElevated` placeholder while loading. If the feed item has no image URL or fails to load, **omit the thumbnail slot completely** so the headline cleanly uses full width—never show a broken image box.
- **Article Detail (External Browser / Custom Tab)**:
  - Tapping a news row launches **Chrome Custom Tabs** configured with:
    - Toolbar color = `color.bg.surface` matching current dark/light theme
    - `setShowTitle(true)` and `setUrlBarHidingEnabled(true)`
    - Default share action enabled
  - Fallback chain: `CustomTabsIntent` -> system browser `Intent.ACTION_VIEW` -> Snackbar `"No browser app found"` with `[Copy Link]`.

---

## 7. Screen 6: Stock Detail (Candlestick / K-Line View)

Full specification: [detail.md](detail.md) · 23/5 sessions: [sessions.md](sessions.md)  
Mockups: [detail-dark-1d.html](mockups/detail-dark-1d.html) · [detail-light-1d.html](mockups/detail-light-1d.html) · [detail-overnight-dark.html](mockups/detail-overnight-dark.html) · [detail-overnight-light.html](mockups/detail-overnight-light.html) · [detail-paused-dark.html](mockups/detail-paused-dark.html) · [detail-holiday-light.html](mockups/detail-holiday-light.html) · [detail-dark-1y.html](mockups/detail-dark-1y.html) · [detail-light-1y.html](mockups/detail-light-1y.html) · [detail-landscape-single-pane-dark.html](mockups/detail-landscape-single-pane-dark.html) · [detail-chart-skeleton-dark.html](mockups/detail-chart-skeleton-dark.html) · [detail-unavailable.html](mockups/detail-unavailable.html)

### 7.1 Overview & Visual Cadence
Opened from either the **Stock List** (tap any row) or **Search** (tap any result or suggested row body). Shares the exact iOS Stocks dark (`#000000`) and light (`#FFFFFF`) surface language:
1. **Top Navigation Bar (`52dp`)**:
   - **Single-Pane**: Left Back chevron (`22dp`, `color.accent.interactive`, `48×48dp` target) + contextual back label (`"Stocks"` or `"Search"`). **Two-Pane**: Back chevron is omitted for watchlist tickers because the Watchlist sidebar stays persistently visible on the left (see [two-pane.md](two-pane.md) §3.4); the `✓ Watchlist` / `+ Watchlist` pill aligns cleanly to the top-right of the ticker header row alongside an optional compact `Refresh` button.
   - Right: **Watchlist Pill** (`32dp` visual height inside `48dp` target, `radius = 16dp`):
     - Not in watchlist: filled accent pill **`+ Watchlist`** (`#0A84FF` dark / `#007AFF` light, white text).
     - In watchlist: elevated pill **`✓ Watchlist`** (`color.bg.surfaceElevated`, semantic green checkmark). Tapping removes from watchlist immediately and shows an Undo snackbar (`"Removed <SYMBOL> from watchlist [Undo]"`).
2. **Header & Price Lockup (`paddingHorizontal = 16dp`)**:
   - Bold ticker (`28sp Bold`, `-0.4sp` LS) + inline exchange/currency (`NASDAQ · USD`, `12sp SemiBold`), company name (`14sp Regular`), `0.5dp` divider.
   - Hero price (`36sp Bold tnum`, `-0.6sp` LS) always shows the official regular price, with colored absolute + percent delta (`-11.76 (-7.81%)`, `15sp SemiBold tnum`) + range context (`Today`, `At close`, `Past Year`, etc.).
   - Dedicated secondary extended/session sub-line shows `[Overnight]` / `[Pre-Market]` / `[After Hours]` chip + extended price, extended delta vs. close, and `9:17 PM EST` timestamp — or `[Market closed]` + `Paused · resumes 9:00 PM` / `Holiday · resumes 9:00 PM` / `Resumes Sun 9:00 PM`, plus `[Early close 1:00 PM]` on early-close days.
3. **Range Selector Chips (`1D`, `1W`, `1M`, `3M`, `1Y`, `5Y`)**:
   - 6 evenly distributed chips (`30dp` visual height / `48dp` touch height, `r = 8dp`). Active chip uses neutral elevated fill (`color.chip.selectedBg`), never neon chrome that fights with green/red candles.
   - Mapped to Yahoo Finance `/v8/finance/chart/{symbol}` (`1D`=`1d/5m` w/ `includePrePost=true` & rollup >80 bars; `1W`=`5d/30m`; `1M`=`1mo/1d`; `3M`=`3mo/1d`; `1Y`=`1y/1wk`; `5Y`=`5y/1mo`).
4. **Candlestick (K-Line) Chart Module (Responsive `160–296 dp` plot + `20dp` OHLC strip)**:
   - Height scales continuously from usable Detail `paneHeightDp` (`BoxWithConstraints.maxHeight` inside system bars) via `clamp(160dp, round(0.30 × paneHeightDp), 296dp)` (`238dp` phone portrait, `235dp` cover, `236dp` ref inner landscape `1100×840`, `194–176dp` physical Z Fold 8 `2448×1848px @ 420–460dpi`, `296dp` inner portrait `840×1100`, `160dp` landscape phone `852×393`) — guaranteeing `KEY STATISTICS` header + rows fit above the fold in unfolded landscape with zero scroll.
   - On very short wide single-pane windows (`paneHeightDp < 440dp && paneWidthDp >= 600dp`, e.g., `852 × 393 dp` landscape phone), switches to a **2-column landscape arrangement**: compact `44dp` top bar, left `64%` column with inline price/session + range chips + `160dp` chart + caption, and right `36%` column showing `KEY STATISTICS` + all 8 rows side-by-side with zero scroll ([detail.md](detail.md) §2.4.1).
   - **Light loading skeleton & fast fade-in**: Only while `Loading && candles.isEmpty()` (cold cache, optional `100ms` cache-hit debounce), renders faint gridlines + neutral ghost-candle wave + volume/axis pill stubs directly on transparent `#000000`/`#FFFFFF` (never an opaque blank grey box). Tears down on frame 1 when data is ready and fades live candles in over `160ms` (`0ms` reduced motion; never shown after data-ready; [detail.md](detail.md) §2.4.2).
   - Solid filled green/red bodies (`clamp(slotW × 0.64, 2.0dp, 10.0dp)`, `>= 1.0dp` gap, `1.5dp` min doji height) + `1.2dp` centered high/low wicks.
   - 4 horizontal `0.5dp` gridlines + right-aligned `48dp` Y-axis price gutter + schedule-aligned X-axis ticks (`9 PM`, `4 AM`, `9:30`, `4 PM`, `8 PM` `ET` for US 23/5 trading day `D` spanning `9:00 PM D-1 → 8:00 PM D`) + dotted previous-close baseline (`1D`) + multi-session `1D` shading (`OVERNIGHT` indigo leftmost, `PRE` cyan, unshaded `REGULAR` with `9:30`/`4 PM` open/close markers, `POST` violet; `8–9 PM` `45°` hatched right-edge termination strip only during active daily pause) + honest `"No overnight chart data yet"` caption when bars are absent + compact session legend.
   - Integrated `clamp(28dp, round(0.15 × chartTotalHeightDp), 44dp)` semantic-colored volume sub-bars below candles (automatically omitted when Yahoo omits volume).
   - Fully honors global **`invertGainLoss`** across header delta, extended-hours delta, candlesticks, and volume bars (colors swap, `+`/`-` signs never swap).
5. **Key Statistics 2-Column Grid**:
   - Clean hairline-separated 2-column table (`36dp` rows): `Open`, `Prev Close`, `Day High`, `Day Low`, `52W High`, `52W Low`, `Volume`, `Exchange` — all parsed directly from Yahoo v8 chart metadata with zero extra API calls.
6. **Unavailable / Closed / Error States**:
   - Unlisted tickers (`SPCX`) render `"—"` hero price, `"Quote unavailable"`, disabled range chips, centered `"Chart Data Unavailable"` panel with `[Retry]`, and `"—"` stats while keeping Back and Watchlist toggle functional.
   - Empty `1D` intraday bars on closed markets show `"Market closed"` with a quick `[View 1W]` pill. See [detail.md](detail.md) §4 for complete state matrix.

---

## 8. Loading, Error, Empty & Unavailable-Quote States

| State | Trigger | Visual Treatment | Never Allowed |
|---|---|---|---|
| **Unavailable Quote (`SPCX`)** | Ticker exists in watchlist, Yahoo returns 404 / empty quote / missing `regularMarketPrice` | Row displays exact symbol (`SPCX`) and name (`Space Exploration Technologies`), centered muted dashed line (`3dp/3dp`, `color.market.neutral.stroke`) in sparkline slot, `"—"` (`color.text.secondary`) in price slot, and neutral capsule (`N/A`, `color.market.neutral.capsuleBg` / `capsuleText`). Tapping row shows snackbar explaining quote is unavailable. | Never crash, never hide row silently, never render `$0.00`, `NaN`, or `-100.00%`. |
| **Initial Cold-Start Loading** | First app open before cache exists | Show known watchlist ticker & company names immediately; render animated shimmer (`color.shimmer.base` -> `highlight`, disabled if reduced motion is on) strictly inside the sparkline (`76×34dp`), price (`52×16dp`), and capsule (`74×24dp`) boxes. | Never show a blank white/black screen with a single centered spinner when ticker symbols are already known. |
| **Background / Pull Refresh** | Pull-to-refresh or scheduled tick with cached data already displayed | Standard subtle pull-to-refresh spinner at top of list; existing prices and sparklines stay visible until replaced atomically. | Never clear existing prices to shimmer during a refresh. |
| **Offline / Stale Cache** | Network error when cached quotes exist | Show compact dismissible/auto-clearing warning strip under `"December 6"` (`color.status.warningBg`, `color.status.warningText`, `radius = 10dp`): `"Offline · Showing quotes from 14m ago"` + `"Retry"` link. | Never erase cached watchlist prices when going offline. |
| **Total Network Failure (No Cache)** | Cold start with no network and empty cache | Keep default ticker list visible in unavailable state + compact error card above list (`color.status.errorBg`, `color.status.errorText`): `"Couldn't load market data"` + `"Retry"` button (`48dp` target). | Never show raw stack traces or HTTP 429/500 JSON dumps. |
| **News Loading / Error** | Expanding Business News while loading or offline | Loading: 4 shimmer news rows (meta bar + 2 headline bars + `76×76dp` rounded square). Error: centered message `"Unable to load Business News"` + `[Retry]` button inside the sheet. | Never block or break the Stock List if Yahoo News fails. |
| **Empty Watchlist** | User deletes all tickers | Centered empty state on Stock List: muted chart icon, `"Your watchlist is empty"`, `"Search to add stocks or restore the default list."`, primary `[Search Stocks]` button + secondary `[Restore Defaults]` text button. | Never leave an unexplained blank void. |

---

## 9. Accessibility & Quality Checklist

- **Contrast**: All primary text `>= 21:1`, secondary text `>= 5.2:1` (both dark `#8E8E93` on `#000000`/`#1C1C1E` and light `#6C6C70` on `#FFFFFF`), capsule numerals bold/semibold high-contrast `#FFFFFF`.
- **Color-blind friendliness**: Every percent change explicitly carries `+` or `-` signs in addition to green/red color coding, and sparklines show directional slope + previous-close dotted baseline.
- **Touch targets**: All interactive controls (`•••`, Search, Edit minus-circle, drag handle, settings rows, switches, Retry buttons) guarantee a minimum `48dp × 48dp` touch target even when the visual control is more compact.
- **TalkBack semantics**: Each Stock List row merges into a concise spoken summary, e.g. `"VOO, Vanguard S&P 500 ETF, 669 dollars 37 cents, down 1.49 percent"` (or `"SPCX, Space Exploration Technologies, quote unavailable"`).
- **Font scaling**: Test up to `fontScale = 1.3×`; company names ellipsize cleanly on 1 line, percent capsules allow horizontal expansion up to `84dp` before shrinking font by `1sp`, and Settings rows grow vertically (`minHeight = 56dp`, never fixed height) so text never clips.
