# Round 5 Design Specification & Conformance Checklist — `market_viewer` v0.1.6

Master specification and implementation handoff for **`info.zhuoyin.marketviewer` v0.1.6**, unifying three major product upgrades while preserving the iOS Stocks aesthetic, US 23/5 session honesty, v0.1.5 dense widget geometry, Two-Pane unfolded layouts, and Round 4b above-the-fold invariants:

1. **Language Setting (`Follow System` / `English` / `简体中文`)** — full app + widget localization & locale-matched date/time formatting: [language.md](language.md)
2. **Widget-Only Refresh Interval + Foreground Live Polling** — dropdown interval picker, adaptive batched polling across sessions, `1D` candle merge, and restrained `"Live"` indicator: [refresh-v016.md](refresh-v016.md)
3. **Positions (Cost Basis, Shares, Day P&L, Unrealized P&L & Auto-Splits)** — industry research + Detail Position Card, entry/edit/clear flows, 23/5 Day P&L math, and idempotent Yahoo v8 split adjustments: [positions-research.md](positions-research.md) · [positions.md](positions.md)

---

## 1. DataStore Schema Extensions (Backwards-Compatible)

All additions use default values and `Json { ignoreUnknownKeys = true }` so v0.1.5 users upgrade cleanly with zero data loss:

```kotlin
@Serializable
enum class AppLanguage { System, English, Chinese }

@Serializable
data class Settings(
    val interval: Interval = Interval.Fifteen,  // Widget-only in v0.1.6
    val invert: Boolean = false,                // Independent of language
    val theme: Theme = Theme.System,
    val language: AppLanguage = AppLanguage.System,
)
```

New DataStore preference key `positions` stores `Map<String, Position>` (`symbol`, `shares`, `avgCost`, `entryDate`, `appliedSplitIds`, `splitHistory`, `dismissedSplitIds`, `updatedAt`)—see [positions.md](positions.md) §1.

---

## 2. Design Token Additions (`tokens.json` Delta Summary)

All existing Dark/Light palette, typography, spacing, radius, session, edit, and two-pane tokens remain authoritative. v0.1.6 adds only the minimal tokens needed for the Live indicator, Settings dropdown, and Split Adjustment banner:

| Token Role | Dark Value | Light Value | Usage |
|---|---|---|---|
| `color.*.live.dot` | `#30D158` | `#248A3D` | `5dp` foreground `"Live"` dot (active & fresh) |
| `color.*.live.delayedDot` | `#FFB340` | `#8A5A00` | `5dp` `"Delayed · Retrying"` dot (backoff / `429`) |
| `color.*.splitBanner.bg` | `#1A0A84FF` | `#12007AFF` | Position Card split-adjustment note background |
| `color.*.splitBanner.border` | `#380A84FF` | `#2E007AFF` | `0.5dp` split-adjustment note border |
| `sizingDp.widgetRefreshMenuWidth` | `248` | `248` | Settings widget-refresh `DropdownMenu` width |
| `sizingDp.positionSheetMaxWidth` | `440` | `440` | Two-Pane centered Position Entry modal max width |
| `sizingDp.positionCardRadius` | `14` | `14` | Detail `MY POSITION` card corner radius |
| `motionMs.liveDotBreath` | `2400` | `2400` | Subtle opacity breath `1.0 → 0.40 → 1.0` (`0ms` reduced motion) |

---

## 3. Complete v0.1.6 Mockup Index (`@2x` PNGs under `mockups/png/`)

All 17 mockups are 100% self-contained HTML authored at `1 CSS px = 1 dp` and rendered via headless Chrome at `2×` DPR (`< 400 KB` each):

| Deliverable | Screen / State | Canvas (`dp`) | HTML | PNG (`@2x`) |
|---|---|---|---|---|
| **A. Language** | Settings w/ Language (EN Dark) | `393 × 852` | [settings-language-dark.html](mockups/settings-language-dark.html) | [settings-language-dark.png](mockups/png/settings-language-dark.png) |
| **A. Language** | Settings w/ Language (EN Light) | `393 × 852` | [settings-language-light.html](mockups/settings-language-light.html) | [settings-language-light.png](mockups/png/settings-language-light.png) |
| **A. Language** | Settings (简体中文 Dark) | `393 × 852` | [settings-language-zh-dark.html](mockups/settings-language-zh-dark.html) | [settings-language-zh-dark.png](mockups/png/settings-language-zh-dark.png) |
| **A. Language** | Stock List Overnight (简体中文 Dark) | `393 × 852` | [list-zh-dark.html](mockups/list-zh-dark.html) | [list-zh-dark.png](mockups/png/list-zh-dark.png) |
| **A. Language** | Stock Detail 1D Overnight (简体中文 Dark) | `393 × 852` | [detail-zh-dark.html](mockups/detail-zh-dark.html) | [detail-zh-dark.png](mockups/png/detail-zh-dark.png) |
| **A. Language** | `4×4` Widget Overnight (简体中文 Dark) | `368 × 378` | [widget-4x4-zh-dark.html](mockups/widget-4x4-zh-dark.html) | [widget-4x4-zh-dark.png](mockups/png/widget-4x4-zh-dark.png) |
| **B. Refresh** | Settings Widget Interval Menu (EN Dark) | `393 × 852` | [settings-widget-interval-menu-dark.html](mockups/settings-widget-interval-menu-dark.html) | [settings-widget-interval-menu-dark.png](mockups/png/settings-widget-interval-menu-dark.png) |
| **B. Refresh** | Settings Widget Interval Menu (EN Light) | `393 × 852` | [settings-widget-interval-menu-light.html](mockups/settings-widget-interval-menu-light.html) | [settings-widget-interval-menu-light.png](mockups/png/settings-widget-interval-menu-light.png) |
| **B. Refresh** | Settings Widget Interval Menu (简体中文 Dark) | `393 × 852` | [settings-widget-interval-menu-zh-dark.html](mockups/settings-widget-interval-menu-zh-dark.html) | [settings-widget-interval-menu-zh-dark.png](mockups/png/settings-widget-interval-menu-zh-dark.png) |
| **C. Positions** | Position Entry Sheet (EN Dark) | `393 × 852` | [position-entry-dark.html](mockups/position-entry-dark.html) | [position-entry-dark.png](mockups/png/position-entry-dark.png) |
| **C. Positions** | Position Entry Sheet (EN Light) | `393 × 852` | [position-entry-light.html](mockups/position-entry-light.html) | [position-entry-light.png](mockups/png/position-entry-light.png) |
| **C. Positions** | Stock Detail w/ Position Card (EN Dark) | `393 × 852` | [detail-position-dark.html](mockups/detail-position-dark.html) | [detail-position-dark.png](mockups/png/detail-position-dark.png) |
| **C. Positions** | Stock Detail w/ Position Card (EN Light) | `393 × 852` | [detail-position-light.html](mockups/detail-position-light.html) | [detail-position-light.png](mockups/png/detail-position-light.png) |
| **C. Positions** | Stock Detail w/ Position Card (简体中文 Dark) | `393 × 852` | [detail-position-zh-dark.html](mockups/detail-position-zh-dark.html) | [detail-position-zh-dark.png](mockups/png/detail-position-zh-dark.png) |
| **C. Positions** | Split-Adjusted Position Card (EN Dark) | `393 × 852` | [split-adjusted-dark.html](mockups/split-adjusted-dark.html) | [split-adjusted-dark.png](mockups/png/split-adjusted-dark.png) |
| **C. Positions** | Split-Adjusted Position Card (EN Light) | `393 × 852` | [split-adjusted-light.html](mockups/split-adjusted-light.html) | [split-adjusted-light.png](mockups/png/split-adjusted-light.png) |
| **C. Positions** | Stock List w/ Held Positions (EN Dark) | `393 × 852` | [list-with-positions-dark.html](mockups/list-with-positions-dark.html) | [list-with-positions-dark.png](mockups/png/list-with-positions-dark.png) |

---

## 4. Round 5 (v0.1.6) Implementation Conformance Checklist

### A. Language & Localization
- [ ] `Settings` includes `LANGUAGE / 语言` section mirroring `THEME` (3 rows: `Follow System / 跟随系统` default, `English`, `简体中文`), with autonyms `English` and `简体中文` always preserved.
- [ ] `Follow System` resolves any `zh-*` device locale → `zh-CN`, all other device locales → `en-US`, and reacts immediately to `onConfigurationChanged`.
- [ ] Switching language applies immediately in-place across Stock List, Detail, Search, Edit Watchlist, Settings, Business News, charts/axes, session headers, holidays, Key Statistics, Positions, snackbars, dialogs, TalkBack labels, and all `2×2`/`2×4`/`4×4` widgets (adapter URI includes language tag).
- [ ] Date/time formatting matches the resolved language (`en-US` 12-hour vs. `zh-CN` 24-hour `HH:mm`, `M月d日 E`, `2024年6月10日`), with zero mixed-language headers.
- [ ] Tickers, company names, exchange codes, `+`/`-`/`%`, tabular numerals, and `invertGainLoss` remain untouched when switching language (never auto-inverts red/green).

### B. Widget-Only Refresh & Foreground Real-Time Polling
- [ ] `Settings` replaces the 6-row `REFRESH INTERVAL` radio card with a single `Widget refresh interval / 小组件刷新频率` dropdown row (`248dp` menu, 6 options, default `15 minutes`), with bilingual footer explaining in-app live updates vs. widget-only scheduling.
- [ ] Foreground loop runs strictly under `lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED)` (pauses immediately when backgrounded, screen off, or covered by `Settings`/`Edit Watchlist`), completely independent of `settings.interval`.
- [ ] Adaptive batch polling uses 1 Yahoo `v7/finance/quote?symbols=…&overnightPrice=true` request per tick (`10s` Regular, `15s` Pre/Post/Crypto, `30s` Overnight, idle when closed/paused), prioritizing the visible Detail ticker and reusing in-memory `SessionCookies` + `crumb`.
- [ ] Active `1D` chart updates/appends the last candle from the 10–15s quote without crossing session/trade-date edges and reconciles full `/v8/finance/chart` bars every `60s` (`REGULAR`) / `120s` (`PRE`/`POST`), or Nasdaq `lastSales` every `60s` (`OVERNIGHT`).
- [ ] Exponential backoff (`base → 30s → 60s → 120s → 300s` cap + `±15%` jitter) respects HTTP `429` / `Retry-After` and `YahooSession` cooldown.
- [ ] Foreground polling never mutates `WidgetRefresh` WorkManager/AlarmManager schedules; launcher widget redraws during foreground use are throttled (`>= 60s` + on `ON_STOP`).
- [ ] Subtle `5dp` `"Live · Updated 9:41:05 PM"` / `"实时 · 更新于 21:41:05"` indicator shows only during active fresh sessions (amber `"Delayed · Retrying"` on backoff; no dot `"As of …"` when closed).

### C. Positions & Automatic Splits
- [ ] Empty state leaves Stock Detail visually unchanged above the fold, showing only a quiet `Add position / 添加持仓` row below `KEY STATISTICS`.
- [ ] Entry/Edit sheet accepts fractional `Shares` (up to 6 decimals, `> 0`), `Average Cost` (up to 4 decimals, `>= 0`), live derived `Total Cost`, and optional `Acquired Date` (default today's trade date, `<= today`); Edit mode exposes `Remove Position` behind a confirmation dialog.
- [ ] Position Card renders directly **below `KEY STATISTICS`** across Portrait, Two-Pane Portrait, Two-Pane Landscape, and Single-Pane Landscape (right `36%` column)—preserving Round 4b's `KEY STATISTICS` above-the-fold guarantee on physical Z Fold 8 with `0 dp` added above stats.
- [ ] Watchlist rows show a subtle `18dp` position sub-line only for held tickers (or compact `100 sh` pill next to Ticker during active extended hours); non-held rows and all home-screen widgets remain unchanged.
- [ ] Math conforms exactly to [positions.md](positions.md) §4: extended mark price during active `OVERNIGHT`/`PRE`/`POST` with basis badge; US 23/5 `9:00 PM ET` rollover for `P_prevClose`; same-day entries (`entryDate == tradeDate`) compute Day P&L against `avgCost`; unavailable quotes (`SPCX`) display `"—"` cleanly.
- [ ] Split checker queries Yahoo v8 `?events=split` at most once per trade date per held ticker (plus on saving backdated entries), applies only splits with `exDate > entryDate` and `splitId !in appliedSplitIds` chronologically (forward & reverse splits), preserves total cost basis, persists `appliedSplitIds` idempotently, does nothing on network/404 failure, and displays the dismissible split-adjustment banner + history.

---

## 5. Fold-8 Polish (Physical Galaxy Z Fold 8 v0.1.5 Retest)

Authoritative decisions and exact specifications addressing all 8 issues found during physical Galaxy Z Fold 8 retesting of v0.1.5 (authoritative widget details also folded into [widgets.md](widgets.md) §3.5, landscape footer into [detail.md](detail.md) §2.4.1 & §2.6, and collapsed header into [two-pane.md](two-pane.md) §3.3).

### 5.1 Issue-by-Issue Decisions & Exact Specs

1. **Widget Undo Empty Row — Implementation Bug (No Design Change)**
   - **Decision**: No design change. Fix in implementation so restoring a removed ticker via `[Undo]` restores the full `Ticker` + cached `Quote` and triggers `notifyAppWidgetViewDataChanged()` with valid state (never rendering a blank row).

2. **Landscape Detail Yahoo Source Footer Clipped** ([detail.md](detail.md) §2.4.1 & §2.6)
   - **Rule**: The Yahoo Finance source attribution footer (`"Yahoo Finance · Pull to refresh"` / `"数据来自 Yahoo Finance · 下拉刷新"`) **must NEVER clip** at the bottom of any landscape viewport. It must either render **100% fully visible above the fold** or remain **cleanly scrollable** all the way past its baseline.
   - **Exact Padding**:
     - **Two-Pane Landscape & Single-Column Detail (`!compact`)**: Footer has `paddingTop = 10dp`, **`paddingBottom = 24dp`** inside `safeDrawingPadding()` (or `24dp + WindowInsets.navigationBars`), `11.5sp` (`LH 15.5sp`, `maxLines = 2`, centered).
     - **Single-Pane Landscape 2-Column (`compact`, `paneHeightDp < 440dp && paneWidthDp >= 600dp`)**: Right stats column (`weight(0.36f)`, `verticalScroll`) gives the footer `paddingTop = 6dp`, **`paddingBottom = 16dp`** (`11sp`, `LH 14.5sp`, `maxLines = 2`, centered); left chart column (`weight(0.64f)`) keeps **`paddingBottom = 12dp`** below the under-chart caption.

3. **`2×2` / `2×4` Last Visible Row Cut in Half — Whole-Row Formula** ([widgets.md](widgets.md) §3.5.4)
   - **Rule**: Always end `2×2` and `2×4` on a **WHOLE row** (`0dp` sliver). A partial next-row peek is allowed **only** if `peekDp >= 12dp` **and** clearly paired with the right-edge scroll pill.
   - **Exact Formula (Overnight & Regular, `dividerDp = 0.5f`, `footerDp = if (extended) 16.5f else 0f`)**:
     - `baseV = clamp(round(0.29f * cornerRadiusDp), 7, 10)` (`8dp` at One UI `R = 28dp`, `7dp` at Pixel/fallback `R <= 24dp`).
     - `availableDp = heightDp - 2 * baseV - footerDp`
     - `minRowDp = 32.0f`, `maxWholeRowDp = 40.0f` (`4×4` uses `37.0f..39.0f` with `headerDp = 27.5f`).
     - **`maxVisibleFullRows = floor((availableDp + 0.5f) / (minRowDp + 0.5f)).toInt().coerceAtLeast(1)`**
     - **`exactRowDp = (availableDp - (maxVisibleFullRows - 1) * 0.5f) / maxVisibleFullRows`**
     - If `exactRowDp <= maxWholeRowDp`: `rowHeightDp = floor(exactRowDp * 2f) / 2f` (`0.5dp` step), and split any remaining `extraDp` (and `1–2 px` density rounding) evenly into `topPadPx` / `bottomPadPx` so `listHeightPx == maxVisibleFullRows * pitchPx - dividerPx` → **0 px bleed of the next row**.
     - Else (`exactRowDp > maxWholeRowDp`): cap `rowHeightDp = maxWholeRowDp` (`37f` on `4×4`). If `remDp >= 12.0f`, keep as intentional scroll peek; if `remDp < 12.0f`, absorb `remDp` into `topPad` / `bottomPad` so it still ends cleanly on a whole row.
   - **Scroll Pill**: **STAYS** (`2.5dp × 24dp`, `radius = 1.25dp`, `rgba(255,255,255,0.28)` Dark / `rgba(0,0,0,0.20)` Light) whenever `tickers.size > maxVisibleFullRows`, positioned at `marginEnd = 4dp`, `marginTop = max(topPadDp + 16dp, ceil(cornerRadiusDp))` (`>= 28dp` on One UI).

4. **Long Company Names on `2×2` (and `2×4`) Ellipsize** ([widgets.md](widgets.md) §3.5.2)
   - **Decision**: Confirmed **acceptable and preferred over wrapping**. Company names (e.g., `"Space Exploration Technologies"` → `"Space Exploration Tec…"` / `"Space Explor…"`) **MUST** stay strictly single-line (`maxLines = 1`, `ellipsize = end`) across `2×2`, `2×4`, and `4×4`. Never wrap company names to 2 lines.

5. **Removed-From-Watchlist Undo Snackbar Duration** ([detail.md](detail.md) §2.1, [two-pane.md](two-pane.md) §4 & §5.1)
   - **Duration**: **`7000 ms`** (`7.0 s`, `motionMs.undoSnackbarDuration = 7000`, replacing `SnackbarDuration.Short` `4000 ms`).
   - **Scope**: Applies to every destructive watchlist removal with `[Undo]` / `[撤销]` (Stock List swipe-to-delete, Edit Watchlist `−` tap, Two-Pane sidebar removal, and Detail `✓ Watchlist` toggle). Non-destructive info snackbars (`"Added <SYMBOL> to watchlist"`) stay at **`3000 ms`** (`motionMs.infoSnackbarDuration`).
   - **Implementation Note**: Material 3 `SnackbarDuration.Short` = `4000 ms` and `Long` = `10000 ms`; use `withTimeoutOrNull(timeoutMs) { snack.showSnackbar(msg, undoLabel, duration = SnackbarDuration.Indefinite) }` with `timeoutMs = max(7_000L, accessibilityManager.getRecommendedTimeoutMillis(7_000, FLAG_CONTENT_TEXT or FLAG_CONTENT_CONTROLS).toLong())` so exact `7000 ms` timing and TalkBack accessibility extensions both work cleanly.

6. **Two-Pane Portrait Collapsed `"Stocks"` Header Transparency Bug** ([two-pane.md](two-pane.md) §3.3)
   - **Root Cause**: `StockList.kt` used `Color(p.canvas).copy(alpha = .97f)` at `height = 52dp` with no bottom hairline, letting scrolled rows show through in Two-Pane portrait.
   - **Exact Spec (Solid Opaque Surface — Preferred over translucent blur)**:
     - **Height**: **`56 dp`** (`sizingDp.collapsedHeaderHeight = 56`), fully enclosing the `48dp`-target `••• / 🔍` action pill (`top = 4dp`).
     - **Background Color Token & Alpha (`alpha = 1.0f` strictly — NEVER `< 1.0f`)**:
       - **Two-Pane Sidebar (`sidebar > 0`)**:
         - Dark: **`color.twoPane.collapsedHeaderBg` = `#161618`** (`alpha = 1.0f`, `0xFF161618` — subtle elevated step above `sidebarBg` `#0E0E10`).
         - Light: **`color.twoPane.collapsedHeaderBg` = `#F5F5F7`** (`alpha = 1.0f`, `0xFFF5F5F7` — solid sidebar surface + `1dp` ambient shadow `rgba(0,0,0,0.05)`).
       - **Single-Pane (`sidebar == 0`)**: `color.bg.canvas` (`#000000` Dark / `#FFFFFF` Light) at **`alpha = 1.0f`**.
     - **Bottom Divider**: Full-width **`0.5 dp`** `color.divider.hairline` (`#262628` Dark / `#E5E5EA` Light) pinned flush at the bottom of the `56dp` header.
     - **Layering & Alignment**: Render strictly above `LazyColumn`, consume pointer clicks (`clickable(indication = null)` so taps never leak to hidden rows), and align `"Stocks"` / `"股市"` (`17sp Bold`) to **`Alignment.CenterStart` (`paddingStart = 16dp`)** in Two-Pane sidebar (`Alignment.Center` in single-pane) so it never crowds the `••• / 🔍` pill. Trigger at `firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > 44dp` (sidebar) / `60dp` (single-pane).

7. **Compact `2×2` / `2×4` — Drop Per-Row Overnight Line** ([widgets.md](widgets.md) §3.5.1 & §3.5.5)
   - **Decision — Option A Selected**: Drop the per-row Overnight / Pre / Post second line (`"☾ Overnight 667.57 -0.27%"`) **and** remove the per-row inline `☾` glyph completely on **`2×2`** and **`2×4`**. Keep Ticker + single-line ellipsized Company Name, Sparkline (`W >= 155dp`), Regular Price, and Regular `%` Capsule. Session honesty stays intact via the fixed `16dp` bottom caption bar (`☾ Overnight | Close · Fri Dec 4` on `2×2`; `☾ Mon Dec 7 day · Close · Fri Dec 4 | Sun 10:48 PM ↻` on `2×4`). **`4×4` KEEPS** the full per-row Overnight line (contrast: `widget-4x4-overnight-{dark,light}`).
   - **Expected Visible Rows (`Overnight / Regular`, Zero Half-Cut Rows)**:
     - **Pixel Ref (`162dp`, `R = 24dp`)**: `2×2` & `2×4` → **`4` whole (`32.5dp`) / `4` whole (`36.5dp`)** *(at `170–176dp`: `4 / 4–5` whole)*; `4×4` → `7+peek / 8 whole`.
     - **One UI Ref (`162dp`, `R = 28dp`)**: `2×2` & `2×4` → **`4` whole (`32.0dp`) / `4` whole (`36.0dp`)**; `4×4` → `7+peek / 8 whole`.
     - **Fold Cover `5×6` (`140dp`, `R = 28dp`)**: `2×2` & `2×4` → **`3` whole (`35.5dp`) / `3` whole (`40.0dp`)**; `4×4` → `6 whole / 6+peek`.
     - **Fold Cover `4×5` (`180dp`, `R = 28dp`)**: `2×2` & `2×4` → **`4` whole (`36.5dp`) / `5` whole (`32.0dp`)**; `4×4` → `8 whole / 8+peek`.
     - **Fold Inner Portrait (`200dp`, `R = 28dp`)**: `2×2` & `2×4` → **`5` whole (`33.0dp`) / `5` whole (`36.0dp`)**; `4×4` → `9 whole / 9+peek`.
     - **Fold Inner Landscape (`156dp`, `R = 28dp`)**: `2×2` & `2×4` → **`3` whole (`40.0dp`) / `4` whole (`34.5dp`)**; `4×4` → `7 whole / 7+peek`.

8. **`2×2` Corner-Safe Spacing (`R = 28dp` One UI)** ([widgets.md](widgets.md) §3.5.3)
   - **Corner Radius Rule**: Use `@android:dimen/system_app_widget_background_radius` on API 31+ (clamped `[16dp, 32dp]`; One UI reports `24–28dp`), fallback **`24dp`** on API < 31 / unresolved (`22dp` drawable fallback on API < 31).
   - **Corner-Derived Insets**:
     - **Horizontal inset (`hInsetDp`)**: `clamp(round(0.46f * R), 12, 15)` on `W2 >= 155dp` (**`13dp`** at `R = 28dp`, **`12dp`** fallback); `clamp(round(0.42f * R), 11, 13)` on `W1 < 155dp` (**`12dp`** at `R = 28dp`, **`11dp`** fallback).
     - **Top / Bottom inset (`baseVerticalInsetDp`)**: `clamp(round(0.29f * R), 7, 10)` (**`8dp`** at `R = 28dp`, **`7dp`** fallback) — yields **`3.0 dp`** box clearance (`~5.0 dp` text-ink clearance) from the `28dp` corner arc at `(13dp, 8dp)`.
   - **Inward-Pulled `2×2` Column Widths (`168dp` Ref at `R = 28dp`, `142dp` inner)**:
     - Ticker + Company: `weight(1f)` (`56dp` on `168dp`, `43dp` min at `155dp`)
     - **Ticker ↔ Sparkline gap**: **`4 dp`** (tightened from `6dp`)
     - **Sparkline (`W × H`)**: **`28 × 16 dp`** (trimmed from `30 × 17 dp`; hidden on `W1 < 155dp`)
     - **Sparkline ↔ Price gap**: **`6 dp`**
     - **Price + Capsule column width**: **`48 dp`** (`46 × 15 dp` capsule, `r = 4dp`, `9.5sp`; price `11.5sp`, `maxWidth = 48dp`)

### 5.2 Fold-8 Polish Token Additions (`tokens.json`)

| Token | Dark Value | Light Value | Purpose |
|---|---|---|---|
| `color.*.twoPane.collapsedHeaderBg` | `#161618` (`alpha = 1.0`) | `#F5F5F7` (`alpha = 1.0`) | Solid opaque collapsed `"Stocks"` header in Two-Pane sidebar |
| `sizingDp.collapsedHeaderHeight` | `56` | `56` | Collapsed sticky header height enclosing `48dp` pill target |
| `sizingDp.widgetCornerRadiusFallback` | `24` | `24` | Safe-inset corner radius fallback when API < 31 |
| `sizingDp.widgetMinRowHeightCompact` | `32` | `32` | Minimum whole-row height floor for `2×2` / `2×4` |
| `sizingDp.widgetMaxWholeRowHeightCompact` | `40` | `40` | Maximum whole-row stretch ceiling for `2×2` / `2×4` |
| `sizingDp.widgetMinPeekHeight` | `12` | `12` | Minimum intentional scroll peek (never `< 12dp` slivers) |
| `sizingDp.widget2x2SparklineWidth` / `Height` | `28` / `16` | `28` / `16` | Corner-safe `2×2` sparkline dimensions (`W2 >= 155dp`) |
| `sizingDp.widget2x2TickerSparklineGap` | `4` | `4` | Tightened inward gap pulling ticker + sparkline together |
| `sizingDp.widget2x2SparklinePriceGap` | `6` | `6` | Separation between sparkline tail and right-aligned price |
| `sizingDp.widget2x2PriceColumnWidth` | `48` | `48` | Fixed right-aligned price + `46×15dp` capsule column width |
| `motionMs.undoSnackbarDuration` | `7000` | `7000` | Removed-from-watchlist `[Undo]` snackbar duration (`7.0 s`) |
| `motionMs.infoSnackbarDuration` | `3000` | `3000` | Non-destructive info snackbar duration (`3.0 s`) |

### 5.3 Fold-8 Polish Mockups (`@2x` PNGs under `mockups/png/`, `< 400 KB`)

| Deliverable | Screen / State | Canvas (`dp`) | HTML | PNG (`@2x`) |
|---|---|---|---|---|
| **Compact `2×2`** | `2×2` Compact Overnight — Option A (Dark) | `200 × 194` (`168×162` card) | [widget-2x2-compact-dark.html](mockups/widget-2x2-compact-dark.html) | [widget-2x2-compact-dark.png](mockups/png/widget-2x2-compact-dark.png) |
| **Compact `2×2`** | `2×2` Compact Overnight — Option A (Light) | `200 × 194` (`168×162` card) | [widget-2x2-compact-light.html](mockups/widget-2x2-compact-light.html) | [widget-2x2-compact-light.png](mockups/png/widget-2x2-compact-light.png) |
| **Compact `2×4`** | `2×4` Compact Overnight — Option A (Dark) | `368 × 194` (`336×162` card) | [widget-2x4-compact-dark.html](mockups/widget-2x4-compact-dark.html) | [widget-2x4-compact-dark.png](mockups/png/widget-2x4-compact-dark.png) |
| **Compact `2×4`** | `2×4` Compact Overnight — Option A (Light) | `368 × 194` (`336×162` card) | [widget-2x4-compact-light.html](mockups/widget-2x4-compact-light.html) | [widget-2x4-compact-light.png](mockups/png/widget-2x4-compact-light.png) |
| **`2×2` Corners** | `2×2` `28dp` Corner-Safe Overlay (Dark) | `280 × 252` (`168×162` card) | [widget-2x2-corners-dark.html](mockups/widget-2x2-corners-dark.html) | [widget-2x2-corners-dark.png](mockups/png/widget-2x2-corners-dark.png) |
| **`2×2` Corners** | `2×2` `28dp` Corner-Safe Overlay (Light) | `280 × 252` (`168×162` card) | [widget-2x2-corners-light.html](mockups/widget-2x2-corners-light.html) | [widget-2x2-corners-light.png](mockups/png/widget-2x2-corners-light.png) |
| **Contrast `4×4`** | `4×4` Overnight — Keeps Per-Row Line (Dark/Light) | `368 × 378` (`336×346` card) | [widget-4x4-overnight-dark.html](mockups/widget-4x4-overnight-dark.html) · [widget-4x4-overnight-light.html](mockups/widget-4x4-overnight-light.html) | [widget-4x4-overnight-dark.png](mockups/png/widget-4x4-overnight-dark.png) · [widget-4x4-overnight-light.png](mockups/png/widget-4x4-overnight-light.png) |

### 5.4 Fold-8 Polish Implementation Conformance Checklist

- [ ] Widget `[Undo]` restores the full `Ticker` + cached `Quote` and refreshes `RemoteViews` with zero blank rows.
- [ ] Landscape Stock Detail (Two-Pane & compact 2-column) keeps the Yahoo Finance attribution footer 100% visible or cleanly scrollable with `24dp` (`16dp` compact right col) bottom clearance inside `safeDrawingPadding()`.
- [ ] `2×2` and `2×4` drop per-row Overnight text and per-row moon glyphs (**Option A**), showing Ticker + single-line ellipsized Company Name, Sparkline, Regular Price, and Regular `%` Capsule; `4×4` keeps the per-row Overnight line.
- [ ] `2×2` and `2×4` implement `computeRowLayout()` (`32–40dp` whole-row band, pixel-exact padding remainder split) so no `< 12dp` sliver or half-cut row appears on Pixel or Z Fold Cover/Inner; scroll pill stays when `tickers.size > maxVisibleFullRows` at `marginEnd = 4dp`, `marginTop = max(topPadDp + 16dp, ceil(R))`.
- [ ] `2×2` derives horizontal (`12–15dp` on `W2`, `11–13dp` on `W1`) and vertical (`7–10dp`) insets from `@android:dimen/system_app_widget_background_radius` (API 31+, `24dp` fallback), uses `4dp` ticker↔sparkline gap, `28×16dp` sparkline, `6dp` sparkline↔price gap, and `48dp` price column — verified zero corner clip at `R = 28dp`.
- [ ] Removed-from-watchlist `[Undo]` snackbars persist for **`7000 ms`** (respecting Accessibility recommended timeout extensions).
- [ ] Collapsed `"Stocks"` / `"股市"` sticky header uses solid `alpha = 1.0f` background (`#161618` Dark / `#F5F5F7` Light in Two-Pane sidebar; `#000000` / `#FFFFFF` in single-pane), `56dp` height, `0.5dp` bottom hairline, click-through consumption, and `CenterStart` alignment in Two-Pane sidebar.
