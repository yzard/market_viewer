# Unfolded Two-Pane Layout Specification — `market_viewer`

Authoritative adaptive layout specification for **`info.zhuoyin.marketviewer`** on foldables (e.g., **Samsung Galaxy Z Fold 8** unfolded inner display in **both portrait and landscape**), wide resizable emulators, and Android tablets. Follows the existing **iOS Stocks** dark (`#000000` OLED) and light (`#FFFFFF`) aesthetic established in [design-spec.md](design-spec.md), [detail.md](detail.md), [sessions.md](sessions.md), and [tokens.md](tokens.md).

Reference mockups (`1 CSS px = 1 dp`, `@2x` PNGs under `mockups/png/`):
- Inner Portrait (`840 × 1100 dp`): [two-pane-inner-portrait-dark.html](mockups/two-pane-inner-portrait-dark.html) · [two-pane-inner-portrait-light.html](mockups/two-pane-inner-portrait-light.html)
- Inner Landscape (`1100 × 840 dp`): [two-pane-inner-landscape-dark.html](mockups/two-pane-inner-landscape-dark.html) · [two-pane-inner-landscape-light.html](mockups/two-pane-inner-landscape-light.html)
- Edit Watchlist in Two-Pane (`840 × 1100 dp`): [two-pane-edit-dark.html](mockups/two-pane-edit-dark.html)
- Folded Cover Contrast (`345 × 844 dp`): [cover-single-pane-dark.html](mockups/cover-single-pane-dark.html)

---

## 1. Core Product Rule

1. **Unfolded Inner Display (Portrait AND Landscape) → Always Two-Pane**:
   - Fixed **Watchlist Sidebar** on the **LEFT**; tapping any ticker immediately updates that ticker's **Stock Detail** (hero price, session chip, range selector `1D`–`5Y`, candlestick + volume chart, Key Statistics) on the **RIGHT**.
   - **Never fall back to a single stacked page** simply because the unfolded inner screen is held in portrait (`height > width`).
2. **Folded Cover Screen & Standard Phones → Single-Pane**:
   - Retains the existing single-pane flow: full-width Watchlist → full-screen Stock Detail overlay with `< Stocks` Back button.
3. **Never Hardcode Device Models**:
   - Layout mode is driven strictly by **window dimensions (`WindowSizeClass` / `BoxWithConstraints`) + Jetpack `WindowInfoTracker` fold posture (`FoldingFeature`)** — never by `Build.MODEL` or manufacturer checks — so wide Android emulators, tablets, and other foldables receive the exact same two-pane experience.

---

## 2. Exact Breakpoint & Fold-Posture Rule

### 2.1 Decision Formula

Compute the layout mode reactively from the current **activity window bounds** (`windowWidthDp`, `windowHeightDp` via `WindowMetricsCalculator.computeCurrentWindowMetrics` / `currentWindowAdaptiveInfo()`) and live `WindowLayoutInfo` (`FoldingFeature`):

```kotlin
enum class PaneMode { SINGLE_PANE, TWO_PANE }

fun resolvePaneMode(
    windowWidthDp: Dp,
    windowHeightDp: Dp,
    foldingFeature: FoldingFeature?,
): PaneMode {
    // Guard 1: Never show cramped two-pane on a landscape slab phone or rotated cover screen
    // (e.g., 852 x 393 dp or 844 x 345 dp where vertical height cannot fit header + chart + stats).
    if (windowHeightDp < 480.dp) return PaneMode.SINGLE_PANE

    // Rule A: Expanded wide window (inner landscape, large inner portrait >= 840dp, tablets, wide emulators).
    if (windowWidthDp >= 840.dp) return PaneMode.TWO_PANE

    // Rule B: Unfolded inner screen in portrait or medium tablet (600dp..839dp wide AND >= 480dp tall).
    // Covers Galaxy Z Fold inner portrait at higher One UI display zoom (typically 680-839dp wide),
    // whether Samsung emits a FLAT/HALF_OPENED FoldingFeature OR omits displayFeatures when fully flat.
    // Folded cover screens (~320-412dp wide) and split-window halves (< 600dp) fail windowWidthDp >= 600.dp.
    val isFoldOpen = foldingFeature == null ||
        foldingFeature.state == FoldingFeature.State.FLAT ||
        foldingFeature.state == FoldingFeature.State.HALF_OPENED
    if (windowWidthDp >= 600.dp && isFoldOpen) return PaneMode.TWO_PANE

    return PaneMode.SINGLE_PANE
}
```

### 2.2 Why Both `840dp` AND `600dp + height >= 480dp` Are Required

| Device / Window Posture | Typical Window (`W × H dp`) | `W >= 840` | `W >= 600 && H >= 480` | Result |
|---|---|---|---|---|
| **Z Fold 8 Cover (Portrait)** | `345–412 × 844–915` | No | No (`W < 600`) | **Single-Pane** |
| **Z Fold 8 Cover (Landscape)** | `844–915 × 345–412` | Yes | **Blocked (`H < 480`)** | **Single-Pane** |
| **Standard Phone (Portrait)** | `393–430 × 852–932` | No | No (`W < 600`) | **Single-Pane** |
| **Standard Phone (Landscape)** | `852–932 × 393–430` | Yes | **Blocked (`H < 480`)** | **Single-Pane** |
| **Z Fold Inner Split-Screen (Half)** | `~410 × 1050` | No | No (`W < 600`) | **Single-Pane** |
| **Z Fold 8 Inner Portrait (Zoomed)** | `680–839 × 880–1060` | No | **Yes** | **Two-Pane** |
| **Z Fold 8 Inner Portrait (Default)** | **`840 × 1100`** | **Yes** | **Yes** | **Two-Pane** |
| **Z Fold 8 Inner Landscape** | **`1100 × 840`** | **Yes** | **Yes** | **Two-Pane** |
| **Android Tablet / Wide Emulator** | `800×1280` / `1280×800` | Yes / No | **Yes** | **Two-Pane** |

> **Samsung One UI `FoldingFeature` note**: On Galaxy Z Fold devices, `WindowInfoTracker.windowLayoutInfo()` emits a `FoldingFeature` with `State.HALF_OPENED` in Flex/Book mode, and depending on One UI version may emit either `State.FLAT` or an **empty** `displayFeatures` list when fully unfolded flat. Relying on `windowWidthDp >= 600.dp && windowHeightDp >= 480.dp` (in addition to `>= 840.dp`) guarantees Two-Pane activates 100% reliably in unfolded inner portrait across every One UI screen zoom level while strictly excluding every folded cover screen and slab phone in both orientations.

### 2.3 Vertical Hinge / Book-Mode Alignment
When `foldingFeature != null && foldingFeature.orientation == FoldingFeature.Orientation.VERTICAL && foldingFeature.isSeparating`:
- If `foldingFeature.bounds.left` (converted to `dp`) falls within `[280.dp, 440.dp]`, optionally snap the sidebar width to `foldingFeature.bounds.left` and pad the divider gutter by `foldingFeature.bounds.width()` so the vertical pane divider aligns naturally with the physical hinge crease.
- Otherwise, use the standard width-tier sidebar measurement below; never let a non-zero hinge occlusion cut across the ticker text or candlestick Y-axis.

> **v0.1.9 Round 8k update:** Fixed sidebar width tiers in §3.1 below are superseded by [round8k-pane-width.md](round8k-pane-width.md) (30% window base clamped to `248–300 dp`, raised to measured row content, capped at `0.45 × W`).

---

## 3. Exact Pane & Component Measurements (`dp` / `sp`)

### 3.1 Sidebar Width Tiers & Detail Pane Budget

| Width Tier | Window Width (`dp`) | Sidebar Width (`dp`) | Pane Divider (`dp`) | Detail Pane Width (`dp`) | Sidebar Sparkline | Sidebar Capsule |
|---|---|---|---|---|---|---|
| **Compact (Cover / Phone)** | `< 600` *(or `H < 480`)* | `100%` (Single-Pane) | None | Full-screen overlay | `60dp` (`< 360dp`) / `76dp` | `68dp` (`< 360dp`) / `74dp` |
| **Two-Pane Narrow** | `600 – 699` | **`264 dp`** (`size.sidebarWidthCompact`) | **`1 dp`** | `335 – 434 dp` | Hidden (`< 280dp` sidebar) | `68 × 23 dp` |
| **Two-Pane Medium** | `700 – 839` | **`304 dp`** (`size.sidebarWidthMedium`) | **`1 dp`** | `395 – 534 dp` | `54 × 30 dp` | `70 × 23 dp` |
| **Two-Pane Inner Portrait** *(ref `840 × 1100`)* | **`840 – 1023`** | **`324 dp`** (`size.sidebarWidthPortrait`) | **`1 dp`** | **`515 dp`** *(at `840dp`)* | **`60 × 30 dp`** | **`70 × 24 dp`** |
| **Two-Pane Inner Landscape & Tablet** *(ref `1100 × 840`)* | **`>= 1024`** | **`360 dp`** (`size.sidebarWidthLandscape`) | **`1 dp`** | **`739 dp`** *(at `1100dp`; content `maxWidth = 760dp` centered if `> 1200dp`)* | **`72 × 32 dp`** | **`74 × 24 dp`** |

### 3.2 Sidebar Row Column Math (Zero Clipping Verified)

- **Inner Portrait Reference (`324 dp` sidebar)**:
  - Outer horizontal padding / card alignment: `16dp` left + `16dp` right = `32dp` → **`292 dp`** content width.
  - Columns: Left Ticker/Company **`weight(1f)` = `142 dp`** (`minWidth = 112dp`) + `8dp` gap + Sparkline **`60 dp`** + `8dp` gap + Right Price/Capsule **`74 dp`** = **`292 dp`**.
- **Inner Landscape Reference (`360 dp` sidebar)**:
  - Outer horizontal padding: `16dp` left + `16dp` right = `32dp` → **`328 dp`** content width.
  - Columns: Left Ticker/Company **`weight(1f)` = `154 dp`** + `12dp` gap + Sparkline **`72 dp`** + `12dp` gap + Right Price/Capsule **`78 dp`** = **`328 dp`**.
- **Row Height**:
  - Standard regular-hours row: **`66 dp`** (`68dp` in single-pane; `66dp` in sidebar keeps 11 rows comfortably scannable alongside the `72dp` docked News bar).
  - Active extended-hours row (`OVERNIGHT` / `PRE_MARKET` / `AFTER_HOURS` with live extended quote): expands cleanly to **`74 dp`** to accommodate the `☾ Overnight  138.07  -0.53%` sub-line (identical rule to [sessions.md](sessions.md) §6).
- **Sidebar Typography**:
  - Header `"Stocks"`: **`26sp` Bold** (LH `30sp`, LS `-0.4sp`, `color.text.primary`).
  - Header Date (`en-US` `Locale.US`, `"MMMM d"`, e.g. `"December 6"`): **`22sp` SemiBold** (LH `26sp`, LS `-0.3sp`, `color.text.secondary`, `marginTop = -1dp`) — preserves the iconic iOS Stocks two-line title/date lockup at sidebar scale without eating excessive vertical height.
  - Top-right `••• / 🔍` stadium pill: **`78 × 34 dp`** (`radius = 17dp`, `48dp` vertical touch target) aligned to top-right of the sidebar header.
  - Row Ticker: `16sp` Bold (`17sp` in Landscape `>= 360dp` sidebar), Company Name: `12.5sp` Regular (`13sp` in Landscape), Price: `15.5sp` SemiBold `tnum` (`16sp` in Landscape), Capsule: `12.5sp` SemiBold `tnum` (`13sp` in Landscape).

### 3.3 Surfaces, Vertical Divider & Selected Row Highlight

| Element | Dark Theme Token & Value | Light Theme Token & Value | Geometry & Notes |
|---|---|---|---|
| **Left Sidebar Canvas** | `color.twoPane.sidebarBg` = **`#0E0E10`** | `color.twoPane.sidebarBg` = **`#F5F5F7`** | Subtle surface elevation separates the persistent sidebar from the chart canvas without muddy gray wash |
| **Right Detail Canvas** | `color.bg.canvas` = **`#000000`** | `color.bg.canvas` = **`#FFFFFF`** | Pure OLED black / pure crisp white preserves maximum candlestick & sparkline contrast |
| **Vertical Pane Divider** | `color.twoPane.paneDivider` = **`#262628`** | `color.twoPane.paneDivider` = **`#E5E5EA`** | Full-height **`1 dp`** (`size.paneDividerWidth`) vertical rule separating sidebar and detail pane |
| **Selected Sidebar Row Card** | `color.twoPane.rowSelectedBg` = **`#242428`** | `color.twoPane.rowSelectedBg` = **`#FFFFFF`** | Inset **`8 dp`** horizontally, **`2 dp`** vertically; **`radius = 12 dp`** (`radius.sidebarSelection`); light mode adds subtle `elevation = 1dp` shadow (`0 1px 3px rgba(0,0,0,0.06)`) |
| **Selected Row Border** | `color.twoPane.rowSelectedBorder` = **`#1AFFFFFF`** (`rgba(255,255,255,0.10)`) | `color.twoPane.rowSelectedBorder` = **`#14000000`** (`rgba(0,0,0,0.08)`) | `0.5 dp` hairline specular border around selected row pill |
| **Selected Leading Accent Bar** | `color.accent.interactive` = **`#0A84FF`** | `color.accent.interactive` = **`#007AFF`** | **`3 dp × 28 dp`** (`radius = 1.5dp`) vertical pill flush `4dp` inside left edge of selected card; preserves full contrast of green/red sparklines & `%` capsules |
| **Adjacent Hairline Rule** | Hidden directly above and below selected row | Hidden directly above and below selected row | Prevents hairline collision with the rounded selection card |
| **Sidebar Business News Dock** | `color.bg.sheetFrosted` / `sheetFallback`, `0.5dp` `color.sheet.topHighlight` | `color.bg.sheetFrosted` / `sheetFallback`, `0.5dp` `color.sheet.topHighlight` | Compact **`72 dp`** + nav inset docked strictly inside the **left sidebar** (`radius.sheetTop = 18dp` top corners, `32×4dp` grabber, `"Business News"` `16sp Bold`, `"Yahoo Finance"` `11.5sp`, trailing chevron-up) |
| **Collapsed Sticky `"Stocks"` Header (v0.1.6 Fold-8 Polish)** | **`color.twoPane.collapsedHeaderBg` = `#161618`** (`alpha = 1.0f`, **100% opaque**) | **`color.twoPane.collapsedHeaderBg` = `#F5F5F7`** (`alpha = 1.0f`, **100% opaque**) | **`height = 56dp`**, full-width `0.5dp` bottom `color.divider.hairline` (`#262628` D / `#E5E5EA` L; Light adds `1dp` ambient shadow). **Never use translucent alpha (`< 1.0f`)** so scrolled ticker rows never bleed or show through in Two-Pane Portrait/Landscape. Renders above `LazyColumn`, consumes pointer clicks, and aligns `"Stocks"` / `"股市"` (`17sp Bold`) to `CenterStart` (`paddingStart = 16dp`) so it never crowds the `••• / 🔍` pill (`top = 4dp`, `48dp` target). Single-pane uses opaque `color.bg.canvas` (`#000000` D / `#FFFFFF` L, `alpha = 1.0f`) + `0.5dp` bottom hairline. |

### 3.4 Right Detail Pane Layout Adaptations

1. **No `< Stocks` Back Button** when displaying a watchlist ticker:
   - Because the Watchlist sidebar is permanently visible, omit the single-pane `< Stocks` back chevron so the detail canvas breathes cleanly from the top edge.
   - **Exception**: Only if a user taps a non-watchlist symbol from Search (not currently in the watchlist), the right pane shows the filled accent **`+ Watchlist`** pill and a subtle trailing **`×`** dismiss chip (or tapping any sidebar row immediately switches back).
2. **Detail Top Header Row (`paddingHorizontal = 20dp` portrait / `24dp` landscape, `paddingTop = 14dp`)**:
   - **Left**: `detailTicker` (`28sp` Bold in portrait / `30sp` Bold in landscape) + inline `detailExchange` (`NASDAQ · USD`, `12sp` SemiBold) + `detailCompany` (`14sp` Regular) + per-ticker schedule subtitle when in 23/5 off-hours (`Schedule: US 23/5 · Nasdaq`, `11.5sp`).
   - **Right**: Compact action group (`gap = 8dp`, aligned to top of header):
     - **`✓ Watchlist`** / **`+ Watchlist`** pill (`32dp` visual height inside `48dp` target, `radius = 16dp`).
     - Optional subtle **`Refresh`** icon button (`32×32dp` visual circle inside `48×48dp` target, `color.bg.surfaceElevated`) for one-tap refresh of the active ticker without needing to pull-scroll on wide screens.
3. **Price & Session Block**:
   - Identical hierarchy to [detail.md](detail.md) & [sessions.md](sessions.md): `36sp` Bold `tnum` hero price, colored delta + range context (`+3.84 (+2.76%) Today`), and dedicated extended-hours / closed-market session sub-line.
   - In **Inner Landscape (`1100 × 840 dp`)**, the range chips (`1D`–`5Y`) sit cleanly aligned across the top of the chart module (`maxWidth = 420dp` left-aligned or full-width spread with generous chip spacing) so the `1D` candlestick plot spans the full **`643 dp` candle area + `48 dp` Y-axis = `691 dp`** width!
4. **Responsive Candlestick Chart Height & Above-the-Fold Arithmetic (Round 4b)**:
   - Driven strictly by the Detail pane's usable height `paneHeightDp` (`BoxWithConstraints.maxHeight` inside `WindowInsets.systemBars`) using the universal formula from [detail.md](detail.md) §2.4.1 — **never hardcoded by device model**:
     - `chartTotalHeightDp = clamp(160dp, round(0.30 × paneHeightDp), 296dp)`
     - `volumePaneHeightDp = clamp(28dp, round(0.15 × chartTotalHeightDp), 44dp)` (`0dp` if no volume), `xAxisHeightDp = 20dp`, `candlePaneHeightDp = chartTotalHeightDp - volumePaneHeightDp - 20dp`.
   - **Inner Portrait Reference (`840 × 1100 dp`, `paneHeightDp = 1048 dp`)**: Clamps to **`296 dp`** (`232dp` candle + `44dp` volume + `20dp` X-axis). Worst-case 23/5 header (`284dp`) + chart (`296dp`) + caption (`22dp`) = `602dp`, leaving `446dp` for all 4 Key Statistics rows + footer.
   - **Inner Landscape Reference (`1100 × 840 dp`, `paneHeightDp = 788 dp`)**: Computes **`236 dp`** (`181dp` candle + `35dp` volume + `20dp` X-axis). Worst-case 23/5 header (`246dp` with inline hero price+delta on `detailWidth >= 560dp`) + chart (`236dp`) + caption (`22dp`) = **`504 dp`**, leaving **`284 dp`** so `KEY STATISTICS` header + **all 4 rows + footer (`194.5 dp`)** fit cleanly above the fold with zero scroll (`+89.5 dp` spare).
   - **Physical Z Fold 8 Unfolded Landscape (`2448 × 1848 px` at `420–460 dpi` → `933 × 704 dp` down to `852 × 643 dp`, `paneHeightDp = 648–587 dp`)**:
     - At `420 dpi` (`paneHeightDp = 648 dp`): `chart = 194 dp` (`145 + 29 + 20`) → `246 + 194 + 22 = 462 dp` → **`186 dp` remaining** → `KEY STATISTICS` header + **all 4 rows (`170.5 dp`)** visible with zero scroll!
     - At `460 dpi` (`paneHeightDp = 587 dp`): `chart = 176 dp` (`128 + 28 + 20`) → `246 + 176 + 22 = 444 dp` → **`143 dp` remaining** → `KEY STATISTICS` header + **3 full rows (`136 dp`)** visible with zero scroll! (Even under absolute worst-case `460 dpi` + `48dp` 3-button nav bar `paneHeightDp = 563dp` + stacked price `270dp`: `chart = 169dp`, `102dp` remaining → **`KEY STATISTICS` header + 2 full rows** fit cleanly above the fold.)
   - **Candlestick Bar Geometry**: Uses the exact existing formula `clamp(slotW × 0.64, 2.0dp, 10.0dp)` (`tokens.json`), so wider detail panes naturally render crisper, better-spaced candles without stretching bodies past `10dp`.
   - **Light Loading Skeleton & Fast Fade-In**: When selecting a ticker whose `(symbol, range)` is cold-cache loading (`Loading && candles.isEmpty()`), render the weightless ghost-candle skeleton directly on `#000000`/`#FFFFFF` (never an opaque grey slab box), apply a `100ms` cache-hit debounce, tear down on frame 1 when data is ready, and fade the live chart in over **`160ms`** (`0ms` reduced motion; see [detail.md](detail.md) §2.4.2). Never show the skeleton after data-ready or while switching cached sidebar tickers.
5. **Key Statistics Grid**:
   - Retains the clean 2-column hairline-separated table with `KEY STATISTICS` + right-aligned session scope label (`Regular session · Fri Dec 4` or `Today · Regular session`), expanding center column gutter from `20dp` (phone) to **`28dp`** (inner portrait) / **`40dp`** (inner landscape).
6. **Independent Scroll**:
   - Left sidebar `LazyColumn` and Right detail `verticalScroll` scroll **completely independently** with separate saved scroll states.

---

## 4. Default Selection & Empty / Unavailable Rules (Never Blank)

The right detail pane must **never** display an empty black/white void when the watchlist has at least one ticker:

| Scenario | Right Pane State | Sidebar Highlight |
|---|---|---|
| **Cold start in Two-Pane (first launch ever)** | Auto-selects **`watchlist.first()`** (default `VOO`) | Row 1 (`VOO`) highlighted |
| **Cold start in Two-Pane (returning user)** | Restores **`lastOpenedSymbol`** from DataStore if present in watchlist; otherwise falls back to `watchlist.first()` | Matching row highlighted (auto-scrolled into view if below fold) |
| **Tap any watchlist row (including `SPCX`)** | Updates `selectedSymbol` & persists `lastOpenedSymbol` immediately; loads/displays that ticker's Detail (`SPCX` shows clean `"Chart Data Unavailable"` panel + `[Retry]`) | Tapped row highlights immediately (`150ms` crossfade) |
| **Currently selected ticker removed** (Edit `−`, swipe-to-delete, or `✓ Watchlist` pill) | Immediately selects adjacent ticker `watchlist.getOrNull(removedIndex) ?: watchlist.lastOrNull()`; if user taps `[Undo]` on the **`7000ms` (`7s`)** snackbar, restores the ticker AND re-selects it | Moves smoothly to replacement row |
| **Watchlist is completely empty (`0` tickers)** | Centered empty state (`"Your watchlist is empty"` + `"Search to add stocks or restore the default list."` + `[Search Stocks]` + `[Restore Defaults]`) | Sidebar shows matching compact `"No symbols"` prompt |
| **Non-watchlist ticker inspected from Search** | Displays that ticker's Detail with filled blue **`+ Watchlist`** pill | Sidebar clears active row highlight until user taps `+ Watchlist` (which appends and highlights it) or taps any sidebar row |

---

## 5. Presentation of Search, Settings, News & Edit Watchlist

### 5.1 Edit Watchlist / Reorder (In-Place Inside Left Sidebar — Detail Stays Live!)
Mockup: [two-pane-edit-dark.html](mockups/two-pane-edit-dark.html)

- **Trigger**: `••• → Edit Watchlist` (or long-press `>= 400ms` on any sidebar row).
- **Behavior**:
  - **Only the left sidebar transitions in-place** into Edit Watchlist mode (`180ms` crossfade, zero quote reload).
  - The **right Stock Detail pane stays 100% live and visible** displaying the currently selected ticker (`selectedSymbol`) — reordering rows (even dragging the currently selected ticker!) **never reloads, blanks, or disturbs the right pane**.
  - The sidebar's docked `"Business News"` bar slides cleanly out (`220ms`) during Edit mode so rows can be dragged down to the bottom of the sidebar, and slides back when exiting.
  - **Sidebar Edit Row Geometry**: Preserves all Round 4 Edit targets (`58dp` row height, `22dp` red `−` circle in `48dp` target, `20×14dp` `≡` drag handle in `48dp` target, `34dp` blue `Done` pill, `elevation = 8dp` lifted drag card, `56dp` edge auto-scroll zone, live-commit to DataStore + immediate widget refresh broadcast).
  - **Subtle Active-Detail Marker During Edit**: The row corresponding to the currently displayed right-pane ticker keeps a quiet `3dp` left `color.accent.interactive` bar (and subtle `#18181B` dark / `#FFFFFF` light tint at rest) so the user knows which ticker is open on the right while organizing the list.
  - **Deleting the currently displayed ticker** during Edit immediately advances the right pane to the adjacent remaining ticker (with **`7000ms` (`7s`)** `[Undo]` snackbar anchored at bottom of the sidebar).
  - **Exit**: Tap **`Done`** (or system Back) → sidebar smoothly returns to viewing mode at the exact same scroll offset; right pane remains uninterrupted.

### 5.2 Search & Add Ticker (Centered Modal Overlay)
- **Presentation**: Centered elevated modal container (`width = min(560dp, windowWidth - 48dp)`, `height = min(84% windowHeight, 720dp)`, `radius = 20dp` `radius.modalOverlay`, `color.bg.canvas`, `0.5dp` hairline border, `elevation = 16dp`) over dimmed `color.bg.scrim` backdrop spanning both panes.
- **Interaction**:
  - Tapping `+` adds the ticker to the end of the watchlist live (updates sidebar behind the scrim + snackbar `"Added <SYMBOL> to your watchlist" [View]`).
  - Tapping a result row body (or `[View]`) dismisses the Search overlay and opens that ticker immediately in the **Right Detail Pane**.
  - Tapping `"Cancel"`, tapping the dimmed scrim, or pressing Back closes Search and returns cleanly to the exact two-pane state (zero reload, scroll position preserved).

### 5.3 Settings (Centered Modal Overlay — Strict "One Option Per Row")
- **Presentation**: Centered elevated modal container (`width = min(540dp, windowWidth - 48dp)`, `height = min(86% windowHeight, 760dp)`, `radius = 20dp`, `color.bg.groupedCanvas`, `0.5dp` border, `elevation = 16dp`) over `color.bg.scrim` backdrop.
- **Layout**: Preserves the exact **"one option per row"** grouped card specification from [design-spec.md](design-spec.md) §5 (`56dp` rows, `Refresh Interval` + WorkManager/AlarmManager footer note, `Invert Gain / Loss Colors` with live swatch preview, `Theme`).
- **Close**: Top-left close `×` (or back arrow), scrim tap, or system Back returns immediately to Two-Pane with all changes (theme, color inversion, refresh cadence) already applied live to both panes and all widgets.

### 5.4 Business News — Hidden in v0.1.9
- **v0.1.9**: The sidebar `"Business News"` dock and the modal News sheet are **removed** (no peek, no swipe/tap trigger, no auto-open on launch). A restored `page = "News"` is coerced to `"Stocks"`. See [round8-v019.md](round8-v019.md) §3. If News returns later, articles open through `openNews(url)` (plain `ACTION_VIEW`, http/https only), not Custom Tabs ([round8-v019.md](round8-v019.md) §9).
- *(Superseded v0.1.x behavior: a `72dp` frosted dock opened a centered `600dp` sheet, and articles opened in a themed Chrome Custom Tab.)*

### 5.5 Positions & P&L (v0.1.9)
- **Edit Positions**: a centered modal card (`560dp`, like Settings), with the detail pane live underneath. See [round8-v019.md](round8-v019.md) §7.
- **P&L**: replaces the right Detail pane in place. See [pnl.md](pnl.md) §2.2.
- **Narrow sidebar header**: the wall clock wraps to a second line that always includes the zone. See [round8-v019.md](round8-v019.md) N1.

---

## 6. Fold / Unfold, Orientation & Back-Button State Preservation

All navigation and UI state (`selectedSymbol`, `lastOpenedSymbol`, `hasExplicitDetailSelection`, `activeRangeBySymbol`, `isEditMode`, `activeOverlay: None | Search | Settings | News`, `sidebarScrollState`, `detailScrollState`) is hoisted in the screen `ViewModel` / `rememberSaveable` so configuration changes (fold, unfold, rotate, resize) **never trigger redundant network refetches or reset scroll positions**.

| Transition | Exact Behavior |
|---|---|
| **Cover (Watchlist List) → Unfold (Inner Portrait or Landscape)** | Switches cleanly to Two-Pane; preserves watchlist scroll offset; right pane shows `lastOpenedSymbol` (if in watchlist) else `watchlist.first()` (never blank). |
| **Cover (Full-Screen Detail for `NVDA`) → Unfold** | Switches cleanly to Two-Pane with `NVDA` highlighted in the left sidebar and `NVDA` Detail preserved on the right (exact active timeframe chip, cached candles, scroll offset; `< Stocks` back button disappears). |
| **Inner Portrait (`840×1100`) ↔ Inner Landscape (`1100×840`)** | **Stays in Two-Pane in BOTH orientations.** Sidebar width adjusts (`324dp ↔ 360dp`), chart width/height reflows smoothly, zero state loss or refetch. |
| **Unfolded Two-Pane (`NVDA` selected) → Fold to Cover Screen** | Persists `lastOpenedSymbol = "NVDA"`. If the user actively selected/interacted with the Detail pane (`hasExplicitDetailSelection == true`), keeps **`NVDA` full-screen Detail** open on Cover with `< Stocks` Back restored so reading isn't interrupted; if Detail was only auto-defaulted on launch (`hasExplicitDetailSelection == false`), returns directly to the **Cover Watchlist** list. |
| **Open Overlay (Search / Settings / News) during Fold or Unfold** | Overlay stays open and seamlessly adapts between centered modal card (Two-Pane) and full-screen overlay/sheet (Single-Pane) without losing search query text or scroll position. |
| **Edit Watchlist Mode during Fold or Unfold** | Stays in Edit Watchlist mode cleanly across fold/unfold/rotation; on unfold, the right Detail pane appears alongside the Edit sidebar automatically. |
| **System Back in Two-Pane** | 1. Dismisses open overlay (Search / Settings / News) → 2. Exits Edit Watchlist mode → 3. If viewing a non-watchlist ticker from Search, restores `lastWatchlistSymbol` → 4. Standard system Back (exits/minimizes app; never leaves a blank right pane). |

---

## 7. Accessibility & Reduced Motion

- **Touch targets**: Every sidebar row (`>= 66dp`), `•••` / `🔍` pill buttons (`48dp` height), Edit `−` and `≡` controls (`48×48dp`), Detail `✓ Watchlist` pill (`48dp` height), and `1D`–`5Y` range chips (`48dp` height) strictly meet the `48dp` minimum accessible target.
- **TalkBack Pane Traversal**: Left sidebar exposes pane title `"Watchlist"` (`Modifier.semantics { paneTitle = "Watchlist" }`); right detail pane exposes `"Stock Detail — <SYMBOL>"`. Selected sidebar row announces `selected = true` (`stateDescription = "Selected"`).
- **Font Scaling (`up to 1.3×`)**: Sidebar company names ellipsize cleanly on 1 line; percent capsules allow up to `+8dp` width expansion before stepping font size down `1sp`; detail Key Statistics rows grow vertically (`minHeight = 36dp`).
- **Reduced Motion**: When `AnimatorDurationScale == 0`, selection crossfades, Edit mode transitions, and modal sheet animations complete instantaneously.
