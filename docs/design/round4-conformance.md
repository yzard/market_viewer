# Round 4 Design Conformance Checklist — v0.1.5 Denser Widget Rows, Watchlist Reorder & Unfolded Two-Pane Layout

Authoritative implementation targets for **v0.1.5** Galaxy Z Fold 8 feedback in `info.zhuoyin.marketviewer`:
1. **Tighter Home-Screen Widget Rows** across `2×2`, `2×4`, and `4×4` (both Regular and Overnight/Extended states).
2. **Watchlist Reorder (iOS Stocks–Style Edit Mode)** with synchronized ordered persistence across the app and all widgets.
3. **Unfolded Two-Pane Layout (Foldables & Wide Windows)** with persistent left Watchlist sidebar + right Stock Detail in **both inner portrait and inner landscape**.

Cross-references:
- Unfolded two-pane layout & breakpoints: [two-pane.md](two-pane.md)
- Widgets & Samsung One UI budgets: [widgets.md](widgets.md)
- Edit Watchlist & Stock List interactions: [design-spec.md](design-spec.md) §1.2, §2, §4 & §7
- Design tokens: [tokens.md](tokens.md) · [tokens.json](tokens.json)
- Round 3 US 23/5 sessions & `en-US` locale rules: [round3-conformance.md](round3-conformance.md) · [sessions.md](sessions.md)
- Reference mockups (`@2x` PNGs under `mockups/png/`):
  - Dense widgets: `widget-2x2-{dark,light,overnight-dark,overnight-light}`, `widget-2x4-{dark,light,overnight-dark,overnight-light}`, `widget-4x4-{dark,light,overnight-dark,overnight-light}`
  - Edit Watchlist & Reorder: `list-edit-dark`, `list-edit-light`, `list-edit-menu`
  - Unfolded Two-Pane & Fold Cover: `two-pane-inner-portrait-{dark,light}`, `two-pane-inner-landscape-{dark,light}`, `two-pane-edit-dark`, `cover-single-pane-dark`
  - Round 4b Landscape & Chart Skeleton: `detail-landscape-single-pane-dark`, `detail-chart-skeleton-dark`

---

## 1. Denser Home-Screen Widget Rows (`2×2`, `2×4`, `4×4`)

### 1.1 Exact Row Heights, Paddings & Typography Targets

| Metric | `2×2` Small | `2×4` Medium (`4w×2h`) | `4×4` Large |
|---|---|---|---|
| **Row Height — Overnight / Extended** | **`33dp`** (`H1 < 152dp`: **`32dp`**) | **`33dp`** (`H1 < 152dp`: **`32dp`**) | **`37dp`** (all `H3`) |
| **Row Height — Regular** | **`35dp`** (`H1 < 152dp`: **`32dp`**) | **`35dp`** (`H1 < 152dp`: **`32dp`**) | **`37dp`** (all `H3`) |
| **Hairline Divider** | `0.5dp` (`color.divider.hairline`) | `0.5dp` (`color.divider.hairline`) | `0.5dp` (`color.divider.hairline`) |
| **Container Padding (`top / bottom / horiz`)** | `6 / 5 / 10 dp` (`H1/W1`: `5 / 5 / 9 dp`) | `6 / 5 / 12 dp` (`H1/W3`: `5 / 5 / 10 dp`) | `7 / 6 / 12 dp` (`H3-Compact/W3`: `6 / 5 / 10 dp`) |
| **Top Header Height** | Omitted | Omitted | **`25dp`** + `0.5dp` rule + `2dp` margin = `27.5dp` |
| **Fixed Extended Footer Height** | **`15.5dp`** (`+ 1dp` margin = `16.5dp`) | **`15.5dp`** (`+ 1dp` margin = `16.5dp`) | **`15.5dp`** (`+ 1dp` margin = `16.5dp`) |
| **Ticker (`sp` / `LH dp`)** | `12.5sp Bold` (`14dp`) | `13.5sp Bold` (`15dp`) | `13.5sp Bold` (`15dp`) |
| **Company / Extended Line 2** | `9.5sp Regular` (`11.5dp`) + inline `8dp` `☾` | `10.5sp Regular` (`12.5dp`) / `9.5sp SemiBold` (`12dp`) | `10.5sp Regular` (`12.5dp`) / `9.5sp SemiBold` (`12dp`) |
| **Price (`sp` / `LH dp`, `tnum`)** | `11.5sp SemiBold` (`13dp`) | `12.5sp SemiBold` (`13.5dp`) | `12.5sp SemiBold` (`14dp`) |
| **Price-to-Capsule Gap** | `1.5dp` | `1.5dp` | `1.5dp` |
| **Percent Capsule (`W × H`, `r`, font)** | `46 × 15 dp` (`W1`: `48 × 15 dp`), `r = 4dp`, `9.5sp` | `60 × 15.5 dp` (`W3`: `56 × 15.5 dp`), `r = 4.5dp`, `10sp` | `60 × 16 dp` (`W3`: `56 × 16 dp`), `r = 4.5dp`, `10sp` |
| **Sparkline (`W × H dp`)** | `30 × 17 dp` (`W1 < 155dp`: hidden) | `56 × 20 dp` (`W3`: `48 × 18 dp`) | `58 × 21 dp` (`W3`: `50 × 19 dp`) |

### 1.2 Expected Visible Rows Checklist (Zero Clipping Inside Any Row)

- [ ] **Reference Canvas (`168×162`, `336×162`, `336×346 dp`)**:
  - `2×2`: **4 full rows** in both Overnight (`133.5 / 134.5dp`) and Regular (`141.5 / 151dp`).
  - `2×4`: **4 full rows** in both Overnight (`133.5 / 134.5dp`) and Regular (`141.5 / 151dp`).
  - `4×4`: **7 full rows + subtle peek** in Overnight (`262 / 289dp`) and **8 full rows** in Regular (`299.5 / 305.5dp`).
- [ ] **Galaxy Z Fold Cover `5×6` Tightest Grid (`132×140`, `268×140`, `268×292 dp`)**:
  - `2×2` (`W1+H1`, `32dp` rows): **3 full rows + peek** Overnight / **4 full rows** Regular (strictly `>= 3` minimum).
  - `2×4` (`W3+H1`, `32dp` rows): **3 full rows + peek** Overnight / **4 full rows** Regular (strictly `>= 3` minimum).
  - `4×4` (`W3+H3-Compact`, `37dp` rows): **6 full rows** Overnight & Regular (strictly `>= 6` minimum).
- [ ] **Galaxy Z Fold Cover `4×5` (`152×180`, `312×180`, `312×368 dp`)**:
  - `2×2`: **4+peek / 5** · `2×4`: **4+peek / 5** · `4×4`: **8 / 8+peek**.
- [ ] **Galaxy Z Fold Inner Portrait (`168×200`, `344×200`, `344×408 dp`)**:
  - `2×2`: **5 / 5+peek** · `2×4`: **5 / 5+peek** · `4×4`: **9 / 9+peek**.
- [ ] **Galaxy Z Fold Inner Landscape (`196×156`, `396×156`, `396×320 dp`)**:
  - `2×2`: **3+peek / 4** · `2×4`: **3+peek / 4** · `4×4`: **7 / 7+peek**.
- [ ] **Zero inner-row clipping**: Verify on One UI Font Size step 5/8 that ticker, company name (or `☾ Overnight 138.07 -0.53%`), regular price, and `%` capsule (`-12.34%`) never clip vertically or truncate `%` numerals.
- [ ] **Vertical scrolling preserved**: `RemoteViews` `ListView` + `RemoteViewsService` scrolls smoothly across all 11+ symbols in all three widget sizes, preserving scroll offset on periodic updates and invalidating factory cache via `$widthTier/$heightTier/$themeKey` URI on Fold hinge events.
- [ ] **Round 3c rules preserved**: All widget dates/times stay strictly `en-US` (`Locale.US`), `America/New_York`, weekday-qualified (`Sun 10:48 PM`), and use unified `Close · Fri Dec 4` (`Fri Dec 4` shortest fallback on `W1 < 155dp`).

---

## 2. Watchlist Reorder & Edit Mode (iOS Stocks Style)

### 2.1 Exact `dp` Geometry & Visual Targets

| Element | Exact Dimension (`dp` / `sp`) | Tokens & Notes |
|---|---|---|
| **Overflow Menu (`•••`)** | `width = 216dp`, `radius = 14dp`, row `minHeight = 48dp`, `paddingHorizontal = 16dp`, icon `18dp` | `color.edit.menuBg`, `0.5dp` `color.edit.menuBorder`, `elevation = 12dp`; items: `Edit Watchlist`, `Refresh Now` (w/ timestamp), `Settings` |
| **Edit Mode Top Bar** | `minHeight = 56dp`, `paddingHorizontal = 16dp`, `paddingVertical = 10dp` | Left: `"Edit Watchlist"` (`20sp Bold`) + `"Drag to reorder · Tap − to remove"` (`12sp Regular`, `text.secondary`) |
| **`Done` Button Pill** | Visual **`height = 34dp`**, **`minWidth = 68dp`**, `paddingHorizontal = 16dp`, **`radius = 17dp`**, **`48dp`** vertical touch target | Fill `color.accent.interactive` (`#0A84FF` D / `#007AFF` L), label `"Done"` `14sp SemiBold` `#FFFFFF` |
| **Edit Row Height** | **`58dp`** (`size.editRowHeight`) | `paddingHorizontal = 16dp`; `0.5dp` hairline divider inset **`52dp`** from start edge (aligns with ticker text) |
| **Leading Remove (`−`) Circle** | Visual **`22dp × 22dp`** circle (`11dp × 2dp` white minus bar, `r = 1dp`) inside **`48dp × 48dp`** touch target | Fill `color.accent.destructive` (`#FF453A` D / `#D70015` L); `14dp` visual gap from circle right edge to ticker column |
| **Trailing Drag Handle (`≡`)** | Visual **`20dp × 14dp`** bounding box inside **`48dp × 48dp`** touch target | 3 rounded bars: each **`18dp × 2dp`** (`r = 1dp`), **`5dp`** vertical pitch (`y = 2, 7, 12dp`); `color.edit.dragHandle` (`#636366` D / `#AEAEB2` L) at rest → `color.edit.dragHandleActive` (`#FFFFFF` D / `#1C1C1E` L) while dragging |
| **Mid-Drag Elevated Row** | **`elevation = 8dp`**, **`radius = 12dp`**, `8dp` horizontal inset, `1.015×` lift scale (`150ms` spring) | Fill `color.edit.dragRowBg` (`#2C2C2E` D / `#FFFFFF` L), `0.5dp` `color.edit.dragRowBorder`, `color.bg.canvas` open drop slot beneath |
| **Edge Auto-Scroll Zone** | **`56dp`** from top or bottom edge of `LazyColumn` | Smooth continuous auto-scroll during drag across long watchlists |
| **Restore Default Footer** | `minHeight = 48dp`, centered `"Restore Default List"` (`14sp Medium`, `color.accent.interactive`) | Opens confirmation dialog before replacing the user's custom order |

### 2.2 Interaction, Persistence & Sync Conformance Checklist

- [ ] **Entry & Zero-Reload Mode Switch**: Entering Edit mode via `••• → Edit Watchlist` (or optional long-press `>= 400ms` on any Stock List row) transitions the Stock List **in-place** without pushing a separate route or refetching quotes. The docked `"Business News"` bottom sheet slides cleanly out of view (`220ms`) during Edit mode and slides back when exiting.
- [ ] **Immediate Drag on Handle + Long-Press on Row**: Touch-down on the trailing `≡` handle (`48×48dp` target) starts dragging immediately with zero long-press delay; long-pressing (`>= 300ms`) anywhere else on an Edit row also lifts and drags the row.
- [ ] **Haptic & Visual Drag Feedback**: Trigger `LongPress` haptic on pickup, light tick on each row-index swap, and soft confirmation tick on drop. Non-dragged rows animate smoothly (`180ms` spring; instant when reduced motion is enabled) to make room for the dragged row.
- [ ] **Live-Commit + `Done` Exit**: Dropping a dragged row or tapping `−` commits the updated list immediately; tapping **`Done`** (or pressing system Back) exits Edit mode back to viewing mode at the exact same scroll offset.
- [ ] **Remove + Undo & Swipe-to-Delete Preserved**:
  - Tapping the leading red `−` circle in Edit mode removes the row immediately (`220ms` collapse) and shows `"Removed <SYMBOL>" [Undo]` (`4s` snackbar).
  - Right-to-left swipe-to-delete remains active on the normal Stock List view (disabled while in Edit mode).
  - Adding tickers remains via the top-right Search (`🔍`) overlay; newly added symbols append to the end of the ordered list.
- [ ] **Ordered Persistence in DataStore**: Persist the watchlist strictly as an **ordered list of symbols** in DataStore (never a `Set<String>` and never alphabetically sorted). Verify custom order survives app kill, cold restart, and device reboot.
- [ ] **App ↔ Widget Order Sync**: The exact same ordered list of symbols drives the app Stock List AND all `2×2`, `2×4`, and `4×4` widgets. Every reorder drop or deletion immediately triggers a widget update broadcast (`notifyAppWidgetViewDataChanged`) so all home-screen widgets reflect the new sequence right away.
- [ ] **TalkBack Accessibility**: Each row in Edit mode exposes custom accessibility actions (**`Move up`**, **`Move down`**, **`Move to top`**, **`Remove <SYMBOL>`**) so screen-reader users can reorder the full list without drag gestures.

---

## 3. Unfolded Two-Pane Layout (Foldables & Wide Windows)

Full specification: [two-pane.md](two-pane.md)

### 3.1 Breakpoint Rule & Exact `dp` Geometry Targets

| Metric | Compact / Cover (`< 600dp` or `H < 480dp`) | Medium Unfolded (`600–839dp`, `H >= 480dp`) | Inner Portrait (`840–1023dp`, ref `840×1100`) | Inner Landscape / Tablet (`>= 1024dp`, ref `1100×840`) |
|---|---|---|---|---|
| **Layout Mode** | **Single-Pane** (List → Detail w/ Back) | **Two-Pane** (Sidebar + Detail) | **Two-Pane** (Sidebar + Detail) | **Two-Pane** (Sidebar + Detail) |
| **Left Sidebar Width** | `100%` | **`264dp`** (`600–699`) / **`304dp`** (`700–839`) | **`324 dp`** (`size.sidebarWidthPortrait`) | **`360 dp`** (`size.sidebarWidthLandscape`) |
| **Vertical Pane Divider** | None | **`1 dp`** (`color.twoPane.paneDivider`) | **`1 dp`** (`color.twoPane.paneDivider`) | **`1 dp`** (`color.twoPane.paneDivider`) |
| **Right Detail Width** | Full-screen overlay | `335–534 dp` | **`515 dp`** *(at `840dp`)* | **`739 dp`** *(at `1100dp`, content max `760dp`)* |
| **Sidebar Sparkline** | `60dp` (`< 360dp`) / `76dp` | Hidden (`< 700dp`) / `54×30dp` | **`60 × 30 dp`** | **`72 × 32 dp`** |
| **Sidebar Capsule** | `68dp` (`< 360dp`) / `74dp` | `68×23dp` / `70×23dp` | **`70 × 24 dp`** | **`74 × 24 dp`** |
| **Sidebar Row Height** | `68dp` (`74dp` ext) | `66dp` (`74dp` ext) | **`66 dp`** (`74dp` ext) | **`66 dp`** (`74dp` ext) |
| **Detail Chart Height** | `clamp(160, 0.30×paneH, 296)` (`238dp` phone / `160dp` land) | `clamp(160, 0.30×paneH, 296)` | **`296 dp`** (`840×1100`) | **`236 dp`** (`1100×840`) / **`194–176 dp`** (Fold 8 `420–460dpi`) |
| **Business News Dock** | `96dp` full-width bottom sheet | `72dp` compact left-sidebar dock | **`72 dp`** compact left-sidebar dock | **`72 dp`** compact left-sidebar dock |

### 3.2 Two-Pane Implementation Conformance Checklist

- [ ] **No Device-Model Hardcodes**: Layout mode is computed solely from current activity window dimensions (`windowWidthDp`, `windowHeightDp`) and Jetpack `WindowInfoTracker` `FoldingFeature` — never `Build.MODEL` or manufacturer checks — so wide Android emulators and tablets get identical Two-Pane behavior.
- [ ] **Exact Breakpoint Rule Enforced**:
  - `windowHeightDp < 480dp` → always **Single-Pane** (prevents landscape phones / rotated Cover screens from entering cramped two-pane).
  - `windowWidthDp >= 840dp && windowHeightDp >= 480dp` → **Two-Pane**.
  - `windowWidthDp >= 600dp && windowHeightDp >= 480dp` when fold posture is open/flat/half-open (including Samsung One UI flat state where `displayFeatures` may be empty) → **Two-Pane**.
  - `windowWidthDp < 600dp` (Z Fold Cover screen, standard phone, split-screen half) → **Single-Pane**.
- [ ] **Inner Portrait Stays Two-Pane**: Rotating an unfolded Galaxy Z Fold 8 (or `840×1100dp` emulator) into portrait **MUST stay in Two-Pane** (never collapses to a stacked single-pane list).
- [ ] **Surface Separation & Selection Highlight**:
  - Sidebar uses `color.twoPane.sidebarBg` (`#0E0E10` dark / `#F5F5F7` light); Detail pane uses pure `color.bg.canvas` (`#000000` dark / `#FFFFFF` light); separated by full-height `1dp` `color.twoPane.paneDivider`.
  - Selected sidebar row renders as a `12dp`-radius elevated highlight card (`color.twoPane.rowSelectedBg`: `#242428` dark / `#FFFFFF` light + subtle shadow) inset `8dp` horizontally with a `0.5dp` `rowSelectedBorder` and a `3dp × 28dp` leading `color.accent.interactive` accent bar (never washing out green/red sparklines or capsules); adjacent hairlines above/below the selected row are hidden.
- [ ] **No Blank Right Pane (Default Selection)**:
  - When entering Two-Pane with no active ticker, automatically select `lastOpenedSymbol` (persisted in DataStore, if still in watchlist) or fall back to `watchlist.first()`.
  - Selecting `SPCX` shows the clean `"Chart Data Unavailable"` panel + `[Retry]` on the right.
  - Deleting the currently selected ticker immediately selects the adjacent remaining ticker (`removedIndex` or `lastIndex`); `[Undo]` restores both the ticker and selection.
  - Only when the watchlist has `0` tickers does the right pane show the centered Empty Watchlist prompt (`[Search Stocks]` + `[Restore Defaults]`).
- [ ] **No `< Stocks` Back Button in Two-Pane Detail**: Omit the single-pane Back chevron for watchlist tickers in Two-Pane; show the `✓ Watchlist` / `+ Watchlist` pill (plus optional compact Refresh button) aligned to top-right of the Detail header.
- [ ] **Edit Watchlist Inside Left Sidebar**: Entering `••• → Edit Watchlist` transitions **only the left sidebar** in-place (`58dp` rows, red `−`, `≡` drag handle, blue `Done` pill, News dock slides out) while keeping the **Right Detail Pane live and untouched** during drag/reorder.
- [ ] **Search, Settings & Business News Overlays**:
  - Search (`maxWidth = 560dp`) and Settings (`maxWidth = 540dp`, strict one option per row) open as centered `20dp`-radius modal cards over `color.bg.scrim`; Business News opens from the sidebar `72dp` dock as a centered `maxWidth = 600dp` modal sheet.
  - Dismissing any overlay returns directly to Two-Pane preserving sidebar scroll offset, selected ticker, chart range, and zero refetch.
- [ ] **Fold / Unfold & Rotation State Preservation**:
  - Hoist `selectedSymbol`, `lastOpenedSymbol`, `hasExplicitDetailSelection`, active chart range, Edit mode, overlay state, and independent pane scroll states in `ViewModel` / `rememberSaveable`.
  - Unfolding from Cover Detail preserves that exact ticker & chart range in the right pane; folding from Two-Pane preserves active Detail when explicitly selected (restoring `< Stocks` Back) or shows Cover Watchlist if only auto-defaulted; system Back never pops the right pane to blank.
- [ ] **Round 3c & `en-US` Locale Preserved**: Sidebar header date (`"December 6"`), Detail session strips, Key Statistics headers (`Regular session · Fri Dec 4`), and timestamps remain strictly `en-US` (`Locale.US`) and `America/New_York` in both panes.

---

## 4. Round 4b — Responsive Chart Height, Single-Pane Landscape & Chart Loading Skeleton

Addresses physical Galaxy Z Fold 8 unfolded landscape testing (`2448 × 1848 px`) where Key Statistics were clipped below the fold and the chart displayed a lingering blank grey rectangle while data had already loaded. Authoritative specs: [detail.md](detail.md) §2.4.1–§2.4.2 & [two-pane.md](two-pane.md) §3.4.

### 4.1 Responsive Chart Height Formula & Posture Targets

- **Universal Rule (Zero Device-Model Hardcodes)**:
  - `chartTotalHeightDp = clamp(160dp, round(0.30 × paneHeightDp), 296dp)` where `paneHeightDp = BoxWithConstraints.maxHeight` inside `WindowInsets.systemBars`.
  - `xAxisHeightDp = 20dp`; `volumePaneHeightDp = clamp(28dp, round(0.15 × chartTotalHeightDp), 44dp)` (`0dp` if no volume); `candlePaneHeightDp = chartTotalHeightDp - volumePaneHeightDp - 20dp`.
- **Verified Targets**:
  - Two-Pane Inner Landscape Ref (`1100 × 840 dp`, `paneH = 788dp`): **`236 dp`** (`181 + 35 + 20`) → `KEY STATISTICS` + **all 4 rows + footer** visible (`0` scroll).
  - Physical Z Fold 8 Landscape (`2448 × 1848 px @ 420–460 dpi` → `933×704` to `852×643 dp`, `paneH = 648–587dp`): **`194–176 dp`** (`145+29+20` to `128+28+20`) → `KEY STATISTICS` + **3–4 full rows** visible (`0` scroll, even under worst-case 23/5 header + 3-button nav bar: header + `>= 2` rows).
  - Two-Pane Inner Portrait (`840 × 1100 dp`, `paneH = 1048dp`): **`296 dp`** (`232 + 44 + 20`).
  - Single-Pane Portrait Phone (`393 × 852 dp`, `paneH = 792dp`): **`238 dp`** (`182 + 36 + 20`).
  - Single-Pane Fold Cover (`345 × 844 dp`, `paneH = 784dp`): **`235 dp`** (`180 + 35 + 20`).
  - Single-Pane Landscape Phone (`852 × 393 dp`, `paneH = 349dp`): **`160 dp`** (`112 + 28 + 20`) in **2-column landscape arrangement**.

### 4.2 Round 4b Conformance Checklist

- [ ] **No Blank Viewport Clip on Unfolded Landscape**: In Two-Pane landscape (`1100 × 840 dp` ref AND physical Z Fold 8 `2448 × 1848 px @ 420–460 dpi`), `KEY STATISTICS` header + at least Row 1 (target: 3–4 full rows) are cleanly visible above the bottom inset with **zero scrolling** even with full 23/5 extended-hours header + `1D` under-chart caption.
- [ ] **Single-Pane Landscape 2-Column Layout (`paneHeightDp < 440dp && paneWidthDp >= 600dp`)**: Landscape phones (`852 × 393 dp`) and wide-but-short single-pane windows switch to a compact `44dp` top bar + `64%` left chart column (`160dp` chart + inline price/session + chips + caption) + `36%` right `KEY STATISTICS` column showing all 8 rows side-by-side (`0` scroll). Narrow-short (`paneWidthDp < 600dp`) falls back cleanly to single-column scroll with `160dp` chart floor.
- [ ] **No Opaque Blank Grey Chart Box**: Cold-cache loading renders the weightless structural skeleton directly on transparent `color.bg.canvas` (4 faint gridlines, neutral ghost-candle wave `color.chart.skeletonBar`, volume stubs, axis pill stubs, `1200ms` clipped sweep; static if reduced motion) while keeping known header/price visible.
- [ ] **Strict Skeleton Visibility & `160ms` Fast Fade-In**: Show skeleton **only** while `Loading && candles.isEmpty()` (with optional `100ms` cache-hit debounce). Tear down on frame 1 when data is ready and fade live chart in over **`160ms`** (`FastOutSlowInEasing`, skeleton out in `100ms`, `0ms` reduced motion). **Never** display the skeleton after data-ready, during range switches (dim old candles to `0.45` + `2dp` top bar), or during pull/background refresh.
