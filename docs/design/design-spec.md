# Screen & Interaction Specification — `market_viewer`

Complete UI, layout, interaction, and state specification for `info.zhuoyin.marketviewer` (Android, Kotlin + Jetpack Compose). All visual tokens are defined in [tokens.md](tokens.md) and [tokens.json](tokens.json). Home-screen widgets and Samsung One UI specs are covered separately in [widgets.md](widgets.md).

---

## 1. Visual Direction & Navigation Model

### 1.1 Aesthetic Reference
The primary screen faithfully reproduces the reference **iOS Stocks** aesthetic adapted natively for Android:
- **Dark theme (default reference)**: Pure `#000000` OLED canvas, crisp `#FFFFFF` typography, `#8E8E93` secondary text, `#262628` inset hairlines, vivid green/red intraday sparklines with soft vertical gradients, fixed-width right-aligned percent capsules, and a translucent frosted `"Business News"` sheet docked at the bottom.
- **Light theme**: Pure `#FFFFFF` list canvas (`#F2F2F7` grouped canvas for Settings), `#000000` primary text, `#6C6C70` WCAG-AA secondary text, `#E5E5EA` dividers, slightly deepened accessible green/red strokes and capsules, and a bright frosted white sheet with soft upward shadow.
- **System theme**: Follows Android `isSystemInDarkTheme()` dynamically without restarting the activity.

### 1.2 Navigation & State Preservation Contract
The Stock List is the single root view. Secondary flows open as **overlays or modal sheets** so closing them never discards scroll position or reloads the Stock List:

| Entry Point | Destination | Presentation | Return Behavior |
|---|---|---|---|
| Top-right Search icon | **Search & Add Ticker** | Full-screen modal overlay (fade + subtle slide-up) | Restores exact Stock List scroll position; newly added tickers append smoothly |
| Top-right `•••` -> `Edit Watchlist` | **Edit Watchlist** | In-place mode transition on the Stock List (no route reload) | Tapping `Done` returns immediately to viewing mode at same scroll offset |
| Top-right `•••` -> `Settings` | **Settings** | Full-screen overlay sheet (slide-in / back-gesture dismiss) | Applies theme, color inversion, and refresh interval live across app and widgets |
| Bottom `"Business News"` sheet | **News List** | Expandable `ModalBottomSheet` / anchored draggable sheet (`Collapsed` <-> `Expanded`) | Dragging down or pressing Back docks sheet back to collapsed height |
| Tap news article row | **Article Detail** | **Chrome Custom Tab** (`CustomTabsIntent`, themed to active dark/light palette); fallback to `Intent.ACTION_VIEW` | Closing Custom Tab returns to expanded News sheet at exact scroll position |

---

## 2. Screen 1: Stock List (Main Screen)

Mockups: [list-dark.html](mockups/list-dark.html) · [list-light.html](mockups/list-light.html)

### 2.1 Vertical Page Structure (Reference Phone: `393 × 852 dp`)
1. **System Status Bar**: Edge-to-edge transparent (`WindowInsets.statusBars`), light icons in dark theme, dark icons in light theme.
2. **Large Editorial Header** (`paddingHorizontal = 16dp`, `paddingTop = 8dp`, `paddingBottom = 12dp`):
   - **Left column**:
     - Line 1: `"Stocks"` — `type.displayTitle` (`34sp`, Bold `700`, `color.text.primary`)
     - Line 2: Localized current date, e.g. `"December 6"` — `type.displayDate` (`34sp`, SemiBold `600`, `color.text.secondary`, `marginTop = -2dp` tight optical lockup matching iOS Stocks)
   - **Top-right Action Pill** (`align = TopEnd`, `marginTop = 4dp`):
     - Stadium container: `width = 84dp`, `height = 36dp`, `radius = 18dp`, fill `color.bg.surfaceElevated` (`#2C2C2E` dark / `#E5E5EA` light), `0.5dp` hairline border.
     - Two side-by-side icon buttons (each `40dp` wide visually, expanded to `48dp` minimum accessible touch height):
       - **More (`•••`)**: Horizontal 3-dot icon (`20dp`, `color.icon.primary`). Opens anchored dropdown menu (`radius = 14dp`, `color.bg.surface`):
         1. `Edit Watchlist` (leading pencil/list icon)
         2. `Refresh Now` (leading refresh icon + subtle muted last-updated timestamp)
         3. `Settings` (leading gear icon)
       - **Search**: Magnifier icon (`18dp`, `color.icon.primary`). Opens **Search & Add Ticker** overlay.
   - **Compact Scrolled Header**: When the user scrolls past the large `"Stocks / December 6"` block (`> 68dp`), a compact `52dp` translucent top bar cross-fades in with centered `"Stocks"` (`17sp Bold`) and keeps the top-right `••• / Search` pill pinned and reachable.
3. **Optional Inline Status Strip** (hidden during normal healthy state):
   - Renders between the header and the first row only when offline/stale (`"Offline · Updated 14m ago"`) or during a fetch failure.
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
  - **Ticker**: `type.rowTicker` (`17sp Bold`), single line, `color.text.primary`.
  - **Company Name**: `type.rowCompany` (`13sp Regular`), `marginTop = 2dp`, `color.text.secondary`, `maxLines = 1`, `TextOverflow.Ellipsis`.
- **Middle Column — Intraday Sparkline (`76dp × 34dp`, `64dp × 34dp` when screen width `< 360dp`)**:
  - Intraday `5m` series (`range=1d&interval=5m`) normalized vertically with `3dp` top/bottom padding.
  - Stroke: `1.5dp`, `StrokeCap.Round`, `StrokeJoin.Round`, colored by semantic market ramp (green/red, swapped when `invertGainLoss = true`).
  - Vertical gradient fill under the polyline: `alpha 0.26 -> 0.00` (dark) / `0.20 -> 0.00` (light).
  - Dotted previous-close baseline: `1.0dp`, `dash = 1.5dp`, `gap = 2.5dp`, `color.sparkline.baseline`. Rendered when `previousClose` lies within the plotted vertical range (creating the authentic iOS Stocks appearance where rows crossing or near previous close show the dotted baseline).
- **Right Column — Price & Percent Capsule (`width = 88dp`, right-aligned)**:
  - **Last Price**: `type.rowPrice` (`16sp SemiBold`, `tnum`), `color.text.primary`, formatted to 2 decimal places (`669.37`; 4 decimals if price `< 1.00`).
  - **Percent Capsule**: `marginTop = 4dp`, fixed `width = 74dp`, `height = 24dp`, `cornerRadius = 6dp`, fill `capsuleBg`. Text right-aligned with `6dp` horizontal inner padding, `type.rowPercent` (`13sp SemiBold`, `tnum`, `color.text.onCapsule`), always showing explicit sign (`+2.76%`, `-1.49%`, `0.00%`).
- **Hairline Divider**: `0.5dp` height, `color.divider.hairline`, inset `16dp` from start (`start = 16dp, end = 0dp`). Omitted after the final row.
- **Row Tap Interaction**: Tapping a valid ticker row toggles the right capsule between **% Change** (`-1.49%`) and **Point Change** (`-10.12`) across all rows simultaneously (classic iOS Stocks gesture; optional secondary affordance). Tapping an unavailable row (`SPCX`) shows a non-blocking snackbar: `"SPCX: Quote currently unavailable from Yahoo Finance"`.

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

### 2.4 Responsive Behavior (Samsung Galaxy Z Fold)
- **Fold Cover Screen (`~320–345 dp` width)**: Sparkline narrows from `76dp` to `60dp`, column gaps tighten from `12dp` to `8dp`, percent capsule narrows to `68dp`, preserving at least `118dp` for Ticker + Company Name with zero clipping.
- **Fold Inner Screen (`~670–740 dp` width)**: Watchlist content constrains to a clean `maxWidth = 600dp` centered column (or optional 2-pane split when unfolded in landscape: Stock List on left `56%`, expanded Business News on right `44%` separated by a `0.5dp` vertical hairline, removing the collapsed bottom sheet in dual-pane mode).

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
- **Feedback on Add**:
  - Button animates immediately from `+` to checkmark `"Added"`.
  - Brief bottom toast: `"Added MSFT to watchlist"`.
  - User may add multiple tickers before tapping `"Cancel"` / `"Done"` or swiping Back.

---

## 4. Screen 3: Edit & Remove Watchlist

Two complementary deletion paths—fast swipe for one-off removals and dedicated Edit Mode for bulk cleanup or reordering.

### 4.1 Swipe-to-Delete (Directly on Stock List)
- Right-to-left `SwipeToDismissBox` on any watchlist row.
- **Reveal background**: Solid `color.accent.destructive` (`#FF453A` dark / `#D70015` light) with right-aligned white Trash icon + `"Delete"` label (`14sp SemiBold`).
- **Threshold**: `40%` row width swipe triggers removal (with light haptic tick on threshold cross).
- **Undo**: Immediately removes row with smooth height collapse (`220ms`) and displays an Undo Snackbar (`"Removed AMD" [Undo]`, `4s` duration) positioned `12dp` above the collapsed Business News sheet.

### 4.2 Edit Watchlist Mode (via `•••` -> `Edit Watchlist`)
- **Header transformation**:
  - Title changes to `"Edit Watchlist"` (`20sp Bold`) or retains `"Stocks"` with a highlighted `"Done"` pill (`color.accent.interactive`) replacing the `••• / Search` pill.
  - Secondary subtle action in header or list footer: `"Restore Default List"` (opens confirmation dialog `"Restore default 11 tickers? Your current list order will be replaced." [Cancel] [Restore]`).
- **Row Anatomy (`height = 60dp`)**:
  - **Leading**: Solid red minus-circle (`−`) icon (`22dp` circle inside `48dp` touch target, `color.accent.destructive`). Tapping removes the row immediately (or slides out a confirm `"Delete"` pill on the right—single tap + Undo snackbar is preferred on Android for speed).
  - **Center (`weight(1f)`)**: Bold Ticker (`17sp Bold`) + Company Name (`13sp Regular`, single-line ellipsis). Sparkline and price capsule are hidden in Edit mode to reduce visual noise and prevent accidental drags.
  - **Trailing (optional reorder)**: Drag handle (`≡`, `22dp`, `color.text.tertiary`, `48dp` touch target). Pressing and dragging elevates the row (`elevation = 6dp`, subtle `color.bg.surfaceElevated` background) and reorders smoothly.
- **Persistence**: Every removal or reorder writes immediately to local persistence and triggers a widget update broadcast so home-screen widgets reflect the updated watchlist right away.

---

## 5. Screen 4: Settings

Mockups: [settings-dark.html](mockups/settings-dark.html) · [settings-light.html](mockups/settings-light.html)

### 5.1 Strict "One Option Per Row" Layout
Every selectable option and toggle occupies its own full-width row (`minHeight = 52–56dp`) inside rounded grouped cards (`radius = 14dp`, `color.bg.surface`) over `color.bg.groupedCanvas` (`#000000` dark / `#F2F2F7` light). No cramped multi-segment horizontal strips that could wrap or clip on narrow Fold cover screens.

- **Top App Bar (`56dp`)**: Leading back chevron (`48dp` touch target), title `"Settings"` (`20sp Bold`, `color.text.primary`).
- **Section 1: `REFRESH INTERVAL`** (`type.sectionHeader`, `marginBottom = 8dp`):
  - One full-width selectable radio row per interval, separated by `0.5dp` inset dividers (`start = 16dp`):
    1. `1 minute` *(trailing tag: `Live + scheduled`)*
    2. `5 minutes` *(trailing tag: `Live + scheduled`)*
    3. `15 minutes` *(default)*
    4. `30 minutes`
    5. `1 hour`
    6. `Manual only`
  - Selected row shows trailing `color.accent.interactive` checkmark (`20dp`).
  - **Section Footer Copy** (`12sp Regular`, `color.text.secondary`, `paddingHorizontal = 16dp`, `marginTop = 8dp`):
    `"Android limits standard periodic background jobs to 15 minutes. Selecting 1 or 5 minutes refreshes live while the app is open and uses scheduled alarms for widgets, which increases battery usage and may be deferred by Doze mode."`
- **Section 2: `COLORS`** (`marginTop = 20dp`):
  - Single full-width toggle row (`minHeight = 64dp`):
    - Left: `"Invert Gain / Loss Colors"` (`16sp Regular`, `color.text.primary`) + subtitle `"Show gains in red and losses in green"` (`13sp Regular`, `color.text.secondary`) + tiny live inline swatch preview (`+1.2%` pill and `-1.2%` pill that flip immediately when toggled!).
    - Right: Material 3 / iOS-style `Switch` (`48dp` touch target).
- **Section 3: `THEME`** (`marginTop = 20dp`):
  - One full-width selectable radio row per theme option:
    1. `Light`
    2. `Dark`
    3. `Follow System` *(default)*
  - Selected row shows trailing `color.accent.interactive` checkmark.
- **Global Footer Note** (`paddingHorizontal = 16dp`, `marginTop = 16dp`):
  - `"All settings apply immediately to both the app and your home-screen widgets."`
  - Optional subtle build/data attribution line below: `"Market data & news via Yahoo Finance · Pull down on Stocks to refresh anytime."`

### 5.2 Refresh Cadence Technical Trade-Off (Design-to-Engineering Contract)
Because Android `WorkManager` enforces `PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS = 15 minutes`, the UI clearly distinguishes the three refresh tiers:
- **1 min / 5 min**: While the app is in the foreground, an in-app coroutine ticker refreshes quotes smoothly at the exact interval. For home-screen widgets in the background, the app schedules `AlarmManager` (`setInexactRepeating` or chained `OneTimeWorkRequest` with initial delay) and transparently informs the user via the section footnote that Android Doze / Samsung Sleeping Apps may coalesce sub-15-minute background ticks.
- **15 min / 30 min / 1 h**: Uses battery-friendly `WorkManager` `PeriodicWorkRequest` with `NetworkType.CONNECTED` constraint.
- **Manual only**: Cancels all background schedules; updates only via pull-to-refresh, `••• -> Refresh Now`, or tapping the widget refresh icon.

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

## 7. Loading, Error, Empty & Unavailable-Quote States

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

## 8. Accessibility & Quality Checklist

- **Contrast**: All primary text `>= 21:1`, secondary text `>= 5.2:1` (both dark `#8E8E93` on `#000000`/`#1C1C1E` and light `#6C6C70` on `#FFFFFF`), capsule numerals bold/semibold high-contrast `#FFFFFF`.
- **Color-blind friendliness**: Every percent change explicitly carries `+` or `-` signs in addition to green/red color coding, and sparklines show directional slope + previous-close dotted baseline.
- **Touch targets**: All interactive controls (`•••`, Search, Edit minus-circle, drag handle, settings rows, switches, Retry buttons) guarantee a minimum `48dp × 48dp` touch target even when the visual control is more compact.
- **TalkBack semantics**: Each Stock List row merges into a concise spoken summary, e.g. `"VOO, Vanguard S&P 500 ETF, 669 dollars 37 cents, down 1.49 percent"` (or `"SPCX, Space Exploration Technologies, quote unavailable"`).
- **Font scaling**: Test up to `fontScale = 1.3×`; company names ellipsize cleanly on 1 line, percent capsules allow horizontal expansion up to `84dp` before shrinking font by `1sp`, and Settings rows grow vertically (`minHeight = 56dp`, never fixed height) so text never clips.
