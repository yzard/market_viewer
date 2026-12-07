# `market_viewer` — Design System & Specification Index

Design artifacts for the Android app **`market_viewer`** (`info.zhuoyin.marketviewer`, Kotlin + Jetpack Compose + Android App Widgets). All screens and widgets follow the reference **iOS Stocks** aesthetic adapted natively for Android, including Samsung One UI and Galaxy Z Fold cover/inner screen ergonomics.

---

## Core Design Documents

| Document | Purpose |
|---|---|
| [design-spec.md](design-spec.md) | Complete screen-by-screen UI, layout, interaction, navigation, and state specification: Stock List (dark/light), Search & Add Ticker, Edit/Remove Watchlist, Settings (one option per row + WorkManager 15-min vs 1m/5m trade-off), Business News sheet + Chrome Custom Tabs detail, Stock Detail summary, and loading/error/unavailable (`SPCX`) states. |
| [detail.md](detail.md) | Authoritative Stock Detail & Candlestick (K-line) specification: exact `dp`/`sp` layout measurements, **Round 4b responsive chart height rule (`clamp(160dp, 0.30 × paneHeightDp, 296dp)`) & above-the-fold vertical budget arithmetic**, **2-column single-pane landscape arrangement** for wide-but-short windows (`< 440dp` pane height), **light chart loading skeleton (no grey box) & `160ms` fast fade-in**, `1D`/`1W`/`1M`/`3M`/`1Y`/`5Y` range chips and Yahoo v8 `/v8/finance/chart` mapping, candle body/wick/volume geometry, 23/5 session shading/gaps, empty/error states, `invertGainLoss` rules, and list/search navigation contract. |
| [two-pane.md](two-pane.md) | **Unfolded Two-Pane Layout (Foldables & Wide Windows)**: window-metric + `FoldingFeature` breakpoint rule (`>= 840dp` OR open `>= 600dp` with `height >= 480dp`; never hardcoded to device models), inner portrait & landscape sidebar widths (`324dp` / `360dp`), `1dp` divider & rounded active-row selection highlight, non-blank default selection (`lastOpenedSymbol` → `watchlist.first()`), in-sidebar Edit Watchlist keeping Detail live, centered Search/Settings/News overlays, and fold/unfold state preservation. |
| [sessions.md](sessions.md) | **Round 3 / 3b / 3c — US 23/5 Trading Sessions, Trade-Date Rules & Per-Ticker Schedules**: per-ticker schedule resolution (`Schedule: US 23/5 · Nasdaq` / `NYSE Arca` / non-US venues), official trade-date rule (`9:00 PM D-1 → 8:00 PM D`), left-to-right `1D` session layout (`OVERNIGHT` → `PRE` → `REGULAR` → `POST`), Nasdaq last-sale overnight trace + stale-feed `> 10 min` amber under-chart caption (zero floating center box), **Round 3c unambiguous trade-date vs. wall-clock string matrix** (`Mon Dec 7 trading day · Sun 10:48 PM EST`), **mandatory `en-US` (`Locale.US`) hard rule**, unified `Close · Fri Dec 4` widget label, holidays/early-close calendar, and refresh scheduling. |
| [tokens.md](tokens.md) | Human-readable design token reference: Dark & Light color palettes, Normal & Inverted gain/loss semantic mappings, candlestick/chart/chip tokens, **23/5 session chip/shading/hatch tokens**, **Two-Pane sidebar/divider/selection tokens**, `sp` typography scale with tabular numerals (`tnum`), `dp` spacing/sizing/corner radii, sparkline & candlestick styling rules, and frosted blur fallbacks. |
| [tokens.json](tokens.json) | Machine-readable JSON source of truth for all colors (including `color.*.session.*`, `color.*.edit.*`, `color.*.twoPane.*`), typography, spacing, sizing, radii, sparkline & candlestick/session-overlay parameters, and motion timings. |
| [widgets.md](widgets.md) | Home-screen widget designs (`2×2`, `2×4`, `4×4` in Dark & Light), **v0.1.5 denser row heights (`33–35dp` / `33–35dp` / `37dp`) & visible row counts (`4 / 4 / 7–8` ref, `3 / 3 / 6` Fold `5×6` min)**, width/height responsive breakpoints, Samsung One UI / Galaxy Z Fold cover & inner screen cell size budgets, recommended `appwidget-provider` XML values, and justified recommendation of `RemoteViews ListView + RemoteViewsService` over Glance `LazyColumn`. |
| [round2-conformance.md](round2-conformance.md) | Round 2 implementation conformance checklist covering widget row counts & geometry, unavailable-quote rendering, Search & Add Ticker, Chrome Custom Tabs news styling, Settings defaults, and Stock Detail candlestick targets. |
| [round3-conformance.md](round3-conformance.md) | **Round 3 / 3b / 3c implementation conformance checklist** for per-ticker resolved schedules, official trade-date rules (`9 PM D-1 → 8 PM D`), US 23/5 sessions, Round 3c unambiguous trade-date vs. wall-clock strings, mandatory `en-US` (`Locale.US`) formatting, unified `Close · Fri Dec 4` widget labels, stale overnight feed `> 10 min` under-chart caption, Key Statistics session header & distinct selected-candle OHLC labeling, and refresh-window scheduling. |
| [round4-conformance.md](round4-conformance.md) | **Round 4 / 4b (v0.1.5) implementation conformance checklist** covering denser widget row heights, Fold cover/inner cell budgets, zero-clipping targets, iOS Stocks–style **Edit Watchlist / Reorder**, **Unfolded Two-Pane Layout** (both inner portrait & landscape), and **Round 4b responsive chart height, 2-column landscape single-pane detail, and light loading skeleton + `160ms` fade-in**. |

---

## Interactive Self-Contained HTML Mockups & Rendered PNGs

All HTML mockups under `mockups/` are **100% self-contained** (zero external fonts, scripts, or network requests) and authored at **1:1 real `dp` proportions** (`1 CSS px = 1 dp`). High-DPI (`2×`) PNG renders are generated via headless Chrome under `mockups/png/`.

### App Screens (`393 × 852 dp`)

| Screen | HTML Mockup | Rendered PNG (`@2x`) |
|---|---|---|
| Stock List — Dark (iOS Stocks reference) | [mockups/list-dark.html](mockups/list-dark.html) | [mockups/png/list-dark.png](mockups/png/list-dark.png) |
| Stock List — Light | [mockups/list-light.html](mockups/list-light.html) | [mockups/png/list-light.png](mockups/png/list-light.png) |
| Stock List — Overnight 23/5 (Dark) | [mockups/list-overnight-dark.html](mockups/list-overnight-dark.html) | [mockups/png/list-overnight-dark.png](mockups/png/list-overnight-dark.png) |
| Stock List — Overnight 23/5 (Light) | [mockups/list-overnight-light.html](mockups/list-overnight-light.html) | [mockups/png/list-overnight-light.png](mockups/png/list-overnight-light.png) |
| Edit Watchlist & Reorder — Dark (mid-drag) | [mockups/list-edit-dark.html](mockups/list-edit-dark.html) | [mockups/png/list-edit-dark.png](mockups/png/list-edit-dark.png) |
| Edit Watchlist & Reorder — Light (mid-drag) | [mockups/list-edit-light.html](mockups/list-edit-light.html) | [mockups/png/list-edit-light.png](mockups/png/list-edit-light.png) |
| More Menu (`•••`) → Edit Watchlist — Dark | [mockups/list-edit-menu.html](mockups/list-edit-menu.html) | [mockups/png/list-edit-menu.png](mockups/png/list-edit-menu.png) |
| Search & Add Ticker | [mockups/search.html](mockups/search.html) | [mockups/png/search.png](mockups/png/search.png) |
| Settings — Dark (one option per row) | [mockups/settings-dark.html](mockups/settings-dark.html) | [mockups/png/settings-dark.png](mockups/png/settings-dark.png) |
| Settings — Light (one option per row) | [mockups/settings-light.html](mockups/settings-light.html) | [mockups/png/settings-light.png](mockups/png/settings-light.png) |
| Business News — Expanded Sheet | [mockups/news.html](mockups/news.html) | [mockups/png/news.png](mockups/png/news.png) |
| Stock Detail `1D` Intraday — Dark | [mockups/detail-dark-1d.html](mockups/detail-dark-1d.html) | [mockups/png/detail-dark-1d.png](mockups/png/detail-dark-1d.png) |
| Stock Detail `1D` Intraday — Light | [mockups/detail-light-1d.html](mockups/detail-light-1d.html) | [mockups/png/detail-light-1d.png](mockups/png/detail-light-1d.png) |
| Stock Detail `1D` Overnight (`NVDA`) — Dark | [mockups/detail-overnight-dark.html](mockups/detail-overnight-dark.html) | [mockups/png/detail-overnight-dark.png](mockups/png/detail-overnight-dark.png) |
| Stock Detail `1D` Overnight (`NVDA`) — Light | [mockups/detail-overnight-light.html](mockups/detail-overnight-light.html) | [mockups/png/detail-overnight-light.png](mockups/png/detail-overnight-light.png) |
| Stock Detail `1D` Daily Pause (8:30 PM Mon) — Dark | [mockups/detail-paused-dark.html](mockups/detail-paused-dark.html) | [mockups/png/detail-paused-dark.png](mockups/png/detail-paused-dark.png) |
| Stock Detail `1D` Holiday (MLK Day 2:00 PM) — Light | [mockups/detail-holiday-light.html](mockups/detail-holiday-light.html) | [mockups/png/detail-holiday-light.png](mockups/png/detail-holiday-light.png) |
| Stock Detail `1Y` Weekly Candles — Dark | [mockups/detail-dark-1y.html](mockups/detail-dark-1y.html) | [mockups/png/detail-dark-1y.png](mockups/png/detail-dark-1y.png) |
| Stock Detail `1Y` Weekly Candles — Light | [mockups/detail-light-1y.html](mockups/detail-light-1y.html) | [mockups/png/detail-light-1y.png](mockups/png/detail-light-1y.png) |
| Stock Detail Single-Pane Landscape (`852 × 393 dp`, 2-Col) — Dark | [mockups/detail-landscape-single-pane-dark.html](mockups/detail-landscape-single-pane-dark.html) | [mockups/png/detail-landscape-single-pane-dark.png](mockups/png/detail-landscape-single-pane-dark.png) |
| Stock Detail Cold-Cache Chart Skeleton — Dark | [mockups/detail-chart-skeleton-dark.html](mockups/detail-chart-skeleton-dark.html) | [mockups/png/detail-chart-skeleton-dark.png](mockups/png/detail-chart-skeleton-dark.png) |
| Stock Detail Unavailable / Closed (`SPCX`) | [mockups/detail-unavailable.html](mockups/detail-unavailable.html) | [mockups/png/detail-unavailable.png](mockups/png/detail-unavailable.png) |

### Foldable Unfolded Two-Pane & Fold Cover Screens

| Screen & Posture | Canvas (`dp`) | Sidebar / Layout | HTML Mockup | Rendered PNG (`@2x`) |
|---|---|---|---|---|
| Unfolded Inner Portrait — Dark | `840 × 1100` | `324dp` sidebar + `1dp` rule + `515dp` detail | [mockups/two-pane-inner-portrait-dark.html](mockups/two-pane-inner-portrait-dark.html) | [mockups/png/two-pane-inner-portrait-dark.png](mockups/png/two-pane-inner-portrait-dark.png) |
| Unfolded Inner Portrait — Light | `840 × 1100` | `324dp` sidebar + `1dp` rule + `515dp` detail | [mockups/two-pane-inner-portrait-light.html](mockups/two-pane-inner-portrait-light.html) | [mockups/png/two-pane-inner-portrait-light.png](mockups/png/two-pane-inner-portrait-light.png) |
| Unfolded Inner Landscape — Dark | `1100 × 840` | `360dp` sidebar + `1dp` rule + `739dp` detail | [mockups/two-pane-inner-landscape-dark.html](mockups/two-pane-inner-landscape-dark.html) | [mockups/png/two-pane-inner-landscape-dark.png](mockups/png/two-pane-inner-landscape-dark.png) |
| Unfolded Inner Landscape — Light | `1100 × 840` | `360dp` sidebar + `1dp` rule + `739dp` detail | [mockups/two-pane-inner-landscape-light.html](mockups/two-pane-inner-landscape-light.html) | [mockups/png/two-pane-inner-landscape-light.png](mockups/png/two-pane-inner-landscape-light.png) |
| Two-Pane Edit Watchlist (Mid-Drag) — Dark | `840 × 1100` | `324dp` Edit sidebar + live `515dp` detail | [mockups/two-pane-edit-dark.html](mockups/two-pane-edit-dark.html) | [mockups/png/two-pane-edit-dark.png](mockups/png/two-pane-edit-dark.png) |
| Folded Cover Screen (Contrast) — Dark | `345 × 844` | Single-pane Watchlist (`60dp` sparkline, `68dp` capsule) | [mockups/cover-single-pane-dark.html](mockups/cover-single-pane-dark.html) | [mockups/png/cover-single-pane-dark.png](mockups/png/cover-single-pane-dark.png) |

### Home-Screen Widgets (Real `dp` Proportions + `16dp` Stage Margin)

| Widget Size & Theme | Card Size (`dp`) | Visible Rows (v0.1.5 Dense) | HTML Mockup | Rendered PNG (`@2x`) |
|---|---|---|---|---|
| `2×2` Small — Dark | `168 × 162` | 4 (`35dp`, scrolls) | [mockups/widget-2x2-dark.html](mockups/widget-2x2-dark.html) | [mockups/png/widget-2x2-dark.png](mockups/png/widget-2x2-dark.png) |
| `2×2` Small Overnight 23/5 — Dark | `168 × 162` | 4 (`33dp`, scrolls) | [mockups/widget-2x2-overnight-dark.html](mockups/widget-2x2-overnight-dark.html) | [mockups/png/widget-2x2-overnight-dark.png](mockups/png/widget-2x2-overnight-dark.png) |
| `2×2` Small Overnight 23/5 — Light | `168 × 162` | 4 (`33dp`, scrolls) | [mockups/widget-2x2-overnight-light.html](mockups/widget-2x2-overnight-light.html) | [mockups/png/widget-2x2-overnight-light.png](mockups/png/widget-2x2-overnight-light.png) |
| `2×2` Small — Light | `168 × 162` | 4 (`35dp`, scrolls) | [mockups/widget-2x2-light.html](mockups/widget-2x2-light.html) | [mockups/png/widget-2x2-light.png](mockups/png/widget-2x2-light.png) |
| `2×4` Medium (`4w×2h`) — Dark | `336 × 162` | 4 (`35dp`, scrolls) | [mockups/widget-2x4-dark.html](mockups/widget-2x4-dark.html) | [mockups/png/widget-2x4-dark.png](mockups/png/widget-2x4-dark.png) |
| `2×4` Medium Overnight 23/5 — Dark | `336 × 162` | 4 (`33dp`, scrolls) | [mockups/widget-2x4-overnight-dark.html](mockups/widget-2x4-overnight-dark.html) | [mockups/png/widget-2x4-overnight-dark.png](mockups/png/widget-2x4-overnight-dark.png) |
| `2×4` Medium Overnight 23/5 — Light | `336 × 162` | 4 (`33dp`, scrolls) | [mockups/widget-2x4-overnight-light.html](mockups/widget-2x4-overnight-light.html) | [mockups/png/widget-2x4-overnight-light.png](mockups/png/widget-2x4-overnight-light.png) |
| `2×4` Medium (`4w×2h`) — Light | `336 × 162` | 4 (`35dp`, scrolls) | [mockups/widget-2x4-light.html](mockups/widget-2x4-light.html) | [mockups/png/widget-2x4-light.png](mockups/png/widget-2x4-light.png) |
| `4×4` Large — Dark | `336 × 346` | 8 (`37dp`, scrolls) | [mockups/widget-4x4-dark.html](mockups/widget-4x4-dark.html) | [mockups/png/widget-4x4-dark.png](mockups/png/widget-4x4-dark.png) |
| `4×4` Large Overnight 23/5 — Dark | `336 × 346` | 7+peek (`37dp`, scrolls) | [mockups/widget-4x4-overnight-dark.html](mockups/widget-4x4-overnight-dark.html) | [mockups/png/widget-4x4-overnight-dark.png](mockups/png/widget-4x4-overnight-dark.png) |
| `4×4` Large Overnight 23/5 — Light | `336 × 346` | 7+peek (`37dp`, scrolls) | [mockups/widget-4x4-overnight-light.html](mockups/widget-4x4-overnight-light.html) | [mockups/png/widget-4x4-overnight-light.png](mockups/png/widget-4x4-overnight-light.png) |
| `4×4` Large — Light | `336 × 346` | 8 (`37dp`, scrolls) | [mockups/widget-4x4-light.html](mockups/widget-4x4-light.html) | [mockups/png/widget-4x4-light.png](mockups/png/widget-4x4-light.png) |

---

## Implementation Handoff Highlights

1. **Color inversion applies globally**: Resolve gain/loss tokens via `invertGainLoss` in a single shared `DesignTokens` helper used by Compose screens and `RemoteViewsFactory` widgets alike.
2. **Unavailable quotes (`SPCX`)**: Never omit, crash, or display `$0.00`—render muted dashed sparkline, `"—"` price, and neutral `"N/A"` capsule (`"—"` on narrow `2×2` widgets).
3. **Widgets on One UI**: Use `RemoteViews ListView + RemoteViewsService` with defensive `minWidth`/`minHeight` below Fold Cover `5×6` cell budgets (`110dp` / `240dp`) and width/height breakpoints (`W1–W4`, `H1–H3`) inside `onAppWidgetOptionsChanged()`.
4. **Overlay state preservation**: Open Stock Detail, Search, Settings, and News Sheet as overlays/sheets so returning to the Stock List (or returning from Detail back to Search) never resets scroll position, clears the search query, or triggers an unnecessary reload.
5. **US 23/5 honesty, Round 3c clarity & `en-US` locale**: Keep Watchlist rows, Widgets, Detail hero price, and Key Statistics (`Regular session · Fri Dec 4`) anchored to official regular-session OHLC; always pair trade dates with weekday-qualified wall-clock times (`Mon Dec 7 trading day · Sun 10:48 PM EST`), unify regular-close widget labels to **`Close · Fri Dec 4`** across `4×4`, `2×4`, and `2×2` (`W1 < 155dp` fallback `Fri Dec 4`), and format every date/time strictly in **`en-US` (`Locale.US`)** (never system locale).
6. **v0.1.5 denser widgets & synchronized watchlist reorder**: Persist the watchlist strictly as an **ordered list of symbols** in DataStore driving both the Stock List and all `2×2`/`2×4`/`4×4` widgets; enter Edit Watchlist in-place via `••• → Edit Watchlist` (or long-press) with `58dp` rows, `20×14dp` `≡` drag handles (`48dp` target), live-commit drops, and immediate widget refresh broadcasts.
7. **Unfolded two-pane layout & Round 4b responsive chart height**: Activate Two-Pane whenever `windowHeightDp >= 480dp` and (`windowWidthDp >= 840dp` OR unfolded `windowWidthDp >= 600dp`) — never hardcoding device models and never collapsing to single-pane in inner portrait. Compute chart height strictly from usable Detail `paneHeightDp` (`clamp(160dp, round(0.30 × paneHeightDp), 296dp)`) so `KEY STATISTICS` + rows stay visible above the fold in both `1100 × 840 dp` reference and physical Z Fold 8 `2448 × 1848 px @ 420–460 dpi`; switch single-pane wide-but-short windows (`paneHeightDp < 440dp && paneWidthDp >= 600dp`, e.g., `852 × 393 dp` landscape phones) to the 2-column landscape arrangement; and replace blank grey loading boxes with a transparent ghost-candle skeleton (`Loading && candles.isEmpty()` only) that fades live candles in over `160ms`.
