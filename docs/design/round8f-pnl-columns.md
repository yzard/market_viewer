# Round 8f — P&L Holdings Table: Split Columns, Column Editor, Drag Reorder/Resize, Frozen Scroll & Header Sort

Specification for upgrading the **持仓明细 / HOLDINGS** table on the P&L (`盈亏`) page in **`info.zhuoyin.marketviewer`** (v0.1.9+). Extends [pnl.md](pnl.md) while keeping the existing P&L visual style (colors, typography, row heights, summary block, and calculations) intact.

**Scope boundary:** All changes in this spec apply **exclusively to the P&L view (`PortfolioScreen(..., edit = false)`)**. The all-positions editor (`PortfolioScreen(..., edit = true)` / `编辑持仓`), `Portfolio.kt` formulas, `Positions.kt` return calculations, and `PositionCard.kt` remain unchanged.

Reference source files:
- `src/android/app/src/main/java/info/zhuoyin/marketviewer/PortfolioScreen.kt`
- `src/android/app/src/main/java/info/zhuoyin/marketviewer/Portfolio.kt`
- `src/android/app/src/main/java/info/zhuoyin/marketviewer/Positions.kt`
- `src/android/app/src/main/java/info/zhuoyin/marketviewer/MarketStore.kt`
- `src/android/app/src/main/java/info/zhuoyin/marketviewer/Models.kt`
- `src/android/app/src/main/res/values{,-zh-rCN}/strings.xml`

Reference mockups (`1 CSS px = 1 dp`, `@2x` PNGs under `mockups/png/`, illustrative worked-example data from [pnl.md](pnl.md) §4.4):
- Fold cover default (`345 × 840 dp`) — zh-CN / EN Dark: [round8f-pnl-cover-zh-dark.html](mockups/round8f-pnl-cover-zh-dark.html) · [round8f-pnl-cover-en-dark.html](mockups/round8f-pnl-cover-en-dark.html)
- Fold inner two-pane default (`1100 × 840 dp`) — zh-CN / EN Dark: [round8f-pnl-inner-zh-dark.html](mockups/round8f-pnl-inner-zh-dark.html) · [round8f-pnl-inner-en-dark.html](mockups/round8f-pnl-inner-en-dark.html)
- Column Edit Sheet (`393 × 852 dp`) — zh-CN Dark: [round8f-pnl-edit-sheet-zh-dark.html](mockups/round8f-pnl-edit-sheet-zh-dark.html)
- Horizontally scrolled with frozen `代码` + active header sort (`345 × 840 dp`) — zh-CN Dark: [round8f-pnl-scrolled-frozen-zh-dark.html](mockups/round8f-pnl-scrolled-frozen-zh-dark.html)

---

## 0. Decision Summary

| # | Requirement | Round 8f Design Decision |
|---|---|---|
| **1** | **11 Split Columns & Unified Labels** (§1, §2.2, §9) | Split `shares` & `avg_cost` out from under the ticker into their own columns; split each P&L `%` (`当日%`, `YTD%`, `开仓%`) into its own column separate from `$` P&L. Default order: **`代码` (locked) \| `持股数量` \| `均价` \| `价格` \| `持仓市值` \| `当日盈亏` \| `当日%` \| `YTD盈亏` \| `YTD%` \| `开仓盈亏` \| `开仓%`** (`en`: `Symbol` \| `Shares` \| `Avg Cost` \| `Price` \| `Mkt Value` \| `Today P&L` \| `Today %` \| `YTD P&L` \| `YTD %` \| `Since open` \| `Since open %`). Each label lives in **one** string resource (`pnl_col_*`) reused across table headers, sort indicators, Column Edit Sheet, TalkBack, and (for the 3 `$` P&L metrics) summary `GainTiles`. |
| **2** | **Unified Table Everywhere** (§2, §2.5) | Keep the existing v0.1.9 table visual grammar (`56dp` rows, sticky header, hairlines, summary responsive split) and **extend it across all window widths**, intentionally replacing v0.1.9's `< 600dp` headerless stacked holding cards (`PortfolioScreen.kt:76, 179`) with the **same frozen-column horizontally scrollable table** (Fold cover `345dp`, phone `393dp`, two-pane portrait `515dp` pane, two-pane landscape `739dp` pane). Required so header tap-to-sort, 11 customizable split columns, and frozen scroll work identically everywhere once top-right `排序` is removed (see §2.5 consistency note). |
| **3** | **Edit Columns Button & Sheet** (§3) | Add an **`Edit` / `编辑`** button on the right of the **`HOLDINGS` / `持仓明细`** section header. Opens a Material 3 `ModalBottomSheet` (`maxWidth = 540dp`) listing all 11 columns: checkbox to show/hide, `↑` (further left) and `↓` (further right) reorder buttons, `代码` / `Symbol` pinned at top, locked, and gray, plus a `Reset to Default` / `恢复默认` footer action. Every change saves immediately. |
| **4** | **Drag Reorder & Drag Resize** (§4) | Long-press (`400ms`, `< 8dp` slop) a movable column header interior → floating ghost + `2.5dp` accent insertion line → drag to reorder (auto-saves on drop). Long-press (`400ms`) a column right-edge divider (`±10dp` hit zone) → `2.5dp` full-height accent guide + width pill → drag to resize within `[minWidthDp, maxWidthDp]` (auto-saves on release). Quick tap (`< 400ms`) anywhere on header → sort. Horizontal drag before `400ms` → table scroll. |
| **5** | **Header Tap-to-Sort & Remove `排序`** (§5) | **Delete** the top-right `排序` / `Sort` `TextButton` and `DropdownMenu` (`PortfolioScreen.kt:57–91`). All 11 columns sort by tapping their header: tapping an inactive header sorts **ascending (`▴`)**; tapping the active header toggles **ascending (`▴`) ↔ descending (`▾`)**. Auto-saves to DataStore. Fresh default: **`market_value` descending (`持仓市值 ▾`)**, matching v0.1.9. |
| **6** | **Frozen `代码` Horizontal Scroll** (§2.4) | One shared `ScrollState` synchronizes the sticky header and every data row pixel-for-pixel (zero `LaunchedEffect` sync, zero idle frames). `代码` / `Symbol` stays frozen on the left with a gray locked header treatment and gains a subtle `6dp` right-edge elevation shadow when `scrollX > 0`. |
| **7** | **Cell Auto-Shrink & Compaction** (§6) | Single-line `tnum` numeric cells step down via `TextMeasurer` from `baseSp` (`13.5sp`/`13.0sp`) to **`9.5sp`** in `0.5sp` increments; if still too wide at `9.5sp`, apply locale-aware compaction (`K`/`M`/`B` in `en`, `万`/`亿` in `zh-CN`, or decimal trim) and re-measure from `baseSp` down to `9.5sp`; hard backstop `TextOverflow.Ellipsis` at `9.5sp` with full uncompacted value in TalkBack. |
| **8** | **DataStore Persistence (`pnlTable.v1`)** (§7) | Persist `order`, `hidden`, sparse `widthsDp`, `sortColumn`, and `sortAscending` in `MarketStore` under key `pnlTable.v1`. Normalized on every read/write: unknown IDs stripped, missing columns appended, `symbol` forced to index `0` and never hidden, widths clamped, hidden sort column falls back cleanly, corrupt JSON falls back to defaults. |

---

## 1. Column Registry (IDs, Labels, Formatting & Widths)

### 1.1 Canonical Columns & Default Order

The 11 columns have immutable string IDs (persisted in DataStore JSON and used in `testTag`s). Order below is the **default left-to-right order** (`index 0..10`). **Single-resource rule:** each column has **one** string resource (`R.string.pnl_col_*`) reused identically by its table header, sort indicator, Column Edit Sheet row, TalkBack description, and (for `today_pnl`, `ytd_pnl`, `open_pnl`) the summary `GainTiles` card (§2.2, §9.1).

| # | `id` | Locked | String Resource | `zh-CN` Label | `en` Label | Reused Surfaces | Align | Default W | Min W | Max W |
|---:|---|:---:|---|---|---|---|---|---:|---:|---:|
| 0 | `symbol` | **Yes** | `pnl_col_symbol` | `代码` | `Symbol` | Header, Sheet, Sort, TalkBack | Left | `76dp` | `64dp` | `132dp`* |
| 1 | `shares` | No | `pnl_col_shares` | `持股数量` | `Shares` | Header, Sheet, Sort, TalkBack | Right | `72dp` | `52dp` | `140dp` |
| 2 | `avg_cost` | No | `pnl_col_avg_cost` | `均价` | `Avg Cost` | Header, Sheet, Sort, TalkBack | Right | `80dp` | `60dp` | `148dp` |
| 3 | `price` | No | `pnl_col_price` | `价格` | `Price` | Header, Sheet, Sort, TalkBack | Right | `78dp` | `60dp` | `148dp` |
| 4 | `market_value` | No | `pnl_col_market_value` | `持仓市值` | `Mkt Value` | Header, Sheet, Sort, TalkBack | Right | `96dp` | `72dp` | `180dp` |
| 5 | `today_pnl` | No | `pnl_col_today_pnl` | `当日盈亏` | `Today P&L` | Header, Sheet, Sort, TalkBack, **Summary Tile 1** | Right | `92dp` | `68dp` | `180dp` |
| 6 | `today_pct` | No | `pnl_col_today_pct` | `当日%` | `Today %` | Header, Sheet, Sort, TalkBack | Right | `72dp` | `56dp` | `132dp` |
| 7 | `ytd_pnl` | No | `pnl_col_ytd_pnl` | `YTD盈亏` | `YTD P&L` | Header, Sheet, Sort, TalkBack, **Summary Tile 2** | Right | `96dp` | `72dp` | `180dp` |
| 8 | `ytd_pct` | No | `pnl_col_ytd_pct` | `YTD%` | `YTD %` | Header, Sheet, Sort, TalkBack | Right | `76dp` | `56dp` | `132dp` |
| 9 | `open_pnl` | No | `pnl_col_open_pnl` | `开仓盈亏` | `Since open` | Header, Sheet, Sort, TalkBack, **Summary Tile 3** | Right | `96dp` | `72dp` | `180dp` |
| 10 | `open_pct` | No | `pnl_col_open_pct` | `开仓%` | `Since open %` | Header, Sheet, Sort, TalkBack | Right | `76dp` | `56dp` | `132dp` |

*\*`symbol` dynamic viewport cap:* On narrow screens (e.g., `345dp` Fold cover), clamp `symbol`'s effective resize ceiling at runtime to `min(132.dp, (tableViewportWidth * 0.40f).coerceAtLeast(64.dp))` (`132dp` on inner/phone, `132dp` → `138dp` capped at `132dp` on `345dp` cover, `120dp` on a `300dp` split-screen window) so the frozen column can never starve the scrollable region.

**Labeling & wrapping rationale:** `pnl.md` §4.6 displays non-USD positions in their native currency (`CA$`, `HK$`, `£`, `€`). Using `Today P&L`, `YTD P&L`, and `Since open` (with `%` columns `Today %`, `YTD %`, and `Since open %`) stays currency-neutral without `$` signs; in `zh-CN`, concise `YTD盈亏` / `YTD%` and `开仓盈亏` / `开仓%` fit cleanly on 1 line at default widths. In English, `Since open` fits on 1 line at `96dp` (even with `▾`), while `Since open %` wraps cleanly onto 2 lines (`maxLines = 2`, §2.4) inside the `44dp` header at default `76dp` width (keeping percentage columns compact over values like `+30.66%`).

**Default width budget (`sum = 910 dp` across all 11 columns):**
- **Fold cover (`345 dp`, full-bleed table with `12dp` leading inset):** Shows frozen `Symbol (76)` + `Shares (72)` + `Avg Cost (80)` + `Price (78)` + `~27dp` horizontal peek of `Mkt Value` (4 full columns + clear scroll cue).
- **Phone (`393 dp`):** Shows `Symbol` through `Price` + `~75dp` peek of `Mkt Value`.
- **Two-pane inner portrait (`840 × 1100 dp`, right pane `515 dp`):** Shows `Symbol` through `Today P&L` (6 full columns) + `~21dp` peek of `Today %`.
- **Two-pane inner landscape (`1100 × 840 dp`, right pane `739 dp`):** Shows `Symbol` through `YTD P&L` (8 full columns) + `~65dp` peek of `YTD %`.
- **When total visible width `<= tableViewportWidth`** (e.g., user hid 4+ columns): columns sit left-aligned at their saved widths with `scrollState.maxValue == 0` (no horizontal scroll, no right-edge shadow on `symbol`). Do **not** stretch columns to fill unused space — stretching would break user-resized column widths.

### 1.2 Cell Content, Typography & Color Tokens

Preserves existing `PortfolioScreen.kt` / `tokens.json` styling (`sans-serif`, `fontFeatureSettings = "tnum"` on every numeric cell, `invertGainLoss` respected identically across `$` and `%`):

| Column `id` | Cell Value Expression | Base Font | Color Token | Loading / Null Behavior |
|---|---|---|---|---|
| `symbol` | `h.ticker.symbol` (optional 2nd line when `h.openedThisYear`: `Opened today` / `今日开仓` or `Opened Feb 10` / `2/10 开仓`, `10sp` Medium `p.secondary`, 1 line ellipsis) | `16sp` Bold | `color.text.primary` (`#FFFFFF` / `#000000`) | Always available immediately (local data). |
| `shares` | `formatShares(h.position.shares)` — grouped `#,##0.######` with trailing zeros stripped (e.g. `100`, `1,250.5`, `0.375`) | `13sp` Medium `tnum` | `color.text.secondary` (`#8E8E93` / `#6C6C70`) | Always available immediately. |
| `avg_cost` | `money(h.position.avgCost, h.currency, signed = false, digits = if (h.position.avgCost < 1.0) 4 else 2)` | `13sp` Medium `tnum` | `color.text.secondary` | Always available immediately. |
| `price` | `money(h.mark.mark, h.currency, signed = false, digits = if ((h.mark.mark ?: 1.0) < 1.0) 4 else 2)` | `13sp` Medium `tnum` | `color.text.secondary` (`color.text.tertiary` for `—`) | `LoadingBar(44dp × 13dp)` if `busy && mark == null`; else `—`. |
| `market_value` | `money(h.mark.value, h.currency, signed = false)` | `13.5sp` SemiBold `tnum` | `color.text.primary` (`color.text.tertiary` for `—`) | `LoadingBar(56dp × 14dp)` if `busy && mark == null`; else `—`. |
| `today_pnl` | `money(h.today?.amount, h.currency, signed = true)` | `13.5sp` SemiBold `tnum` | `gainColor(h.today?.amount)`* | `LoadingBar(52dp × 14dp)` if `busy && mark == null`; else `—`. |
| `today_pct` | `formatGainPercent(h.today?.percent)` (`+2.85%`, `-1.49%`, `0.00%`, `\|x\| >= 1000` → `+1,234%`) | `13sp` SemiBold `tnum` | `gainColor(h.today?.amount)`* (follows `$` sign; if `percent == null` → `color.text.tertiary`) | `LoadingBar(40dp × 13dp)` if `busy && mark == null`; else `—`. |
| `ytd_pnl` | `money(h.ytd?.amount, h.currency, signed = true)` | `13.5sp` SemiBold `tnum` | `gainColor(h.ytd?.amount)`* | `LoadingBar(52dp × 14dp)` if `(busy && mark == null) \|\| (h.ytd == null && h.ticker.symbol in awaiting)`; else `—`. |
| `ytd_pct` | `formatGainPercent(h.ytd?.percent)` | `13sp` SemiBold `tnum` | `gainColor(h.ytd?.amount)`* | `LoadingBar(40dp × 13dp)` if `(busy && mark == null) \|\| (h.ytd == null && h.ticker.symbol in awaiting)`; else `—`. |
| `open_pnl` | `money(h.open?.amount, h.currency, signed = true)` | `13.5sp` SemiBold `tnum` | `gainColor(h.open?.amount)`* | `LoadingBar(52dp × 14dp)` if `busy && mark == null`; else `—`. |
| `open_pct` | `formatGainPercent(h.open?.percent)` | `13sp` SemiBold `tnum` | `gainColor(h.open?.amount)`* | `LoadingBar(40dp × 13dp)` if `busy && mark == null`; else `—`. |

*\*`gainColor(amount: Double?)`:*
- `amount == null` → `color.text.tertiary` (`#636366` dark / `#8E8E93` light)
- `amount == 0.0` → `color.text.secondary` (`#8E8E93` dark / `#6C6C70` light)
- `amount != 0.0` → `p.market(amount, state.settings.invert).stroke` (`#30D158`/`#FF453A` dark, `#248A3D`/`#D70015` light)

**Internal cell padding:** `padding(horizontal = 8.dp)` inside every column cell box (`16dp` total horizontal gutter between adjacent cells' text). The frozen `symbol` column uses `padding(start = inset, end = 8.dp)` where `inset = 14.dp` (`< 360dp`) or `16.dp` (`>= 360dp`), keeping ticker symbols aligned with the summary block above; the scrollable row adds `Spacer(Modifier.width(inset))` after the last visible column.

---

## 2. Layout & Visual Design Across Window Sizes

### 2.1 Top Bar (Sort Button Removed)

- **Single-pane (Fold cover / Phone):**
  - Left: `‹ Stocks` / `‹ 股市` (`TextButton`, `color.accent.interactive`).
  - Title: `P&L` / `盈亏` (`20sp` Bold `color.text.primary`).
  - Right: **EMPTY** — the v0.1.9 `排序` / `Sort` `TextButton` and `DropdownMenu` (`PortfolioScreen.kt:83–91`) are **completely removed**.
- **Two-pane (Fold inner portrait & landscape):**
  - Left: `P&L` / `盈亏` (`26sp` Bold `color.text.primary`).
  - Right: `×` (`Close P&L` / `关闭盈亏`) only — no `排序` / `Sort` button.
- Bottom border: `0.5dp` `color.divider.hairline` (`Rule()`).

### 2.2 Summary Block (Layout Unchanged; `GainTiles` Labels Aligned)

Keep the existing P&L summary block layout, responsive split, and calculations (`PortfolioScreen.kt:106–142`) unchanged:
- Eyebrow (`PORTFOLIO · 6 HOLDINGS` / `持仓组合 · 6 个持仓`) + `LiveStatus` / `As of …` + optional extended basis badge.
- `Total Value` (`30sp` Bold) + `Cost …` + 3 `GainTiles` — stacked vertically on `< 600dp`, side-by-side on `>= 600dp`.
- Basis caption (`pnl_basis_caption`: `Wed Dec 9 trading day · YTD vs Dec 31, 2025 close` / `12月9日 周三交易日 · 年初至今对比 2025年12月31日收盘价`) — explanatory prose, **unchanged**.

**Summary `GainTiles` label decision — YES, align to the final P&L column labels using the exact same single string resources:**
To keep terminology 100% consistent across the summary card, table headers, sort indicators, and Column Edit Sheet (with zero duplicate string definitions), `GainTiles` (`PortfolioScreen.kt:225`) reuses the three P&L dollar column string resources directly:

| Summary Tile | String Resource (Single Source of Truth) | `zh-CN` | `en` | Replaces Legacy Key |
|---|---|---|---|---|
| Tile 1 (Today) | `R.string.pnl_col_today_pnl` | `当日盈亏` | `Today P&L` | `R.string.pnl_today` (`当日` / `Today`) |
| Tile 2 (YTD) | `R.string.pnl_col_ytd_pnl` | `YTD盈亏` | `YTD P&L` | `R.string.pnl_ytd` (`年初至今` / `YTD`) |
| Tile 3 (Since open) | `R.string.pnl_col_open_pnl` | `开仓盈亏` | `Since open` | `R.string.pnl_since_open` (`开仓以来` / `Since Open`) |

- All three labels fit cleanly on 1 line at `11sp` Medium even inside the `345dp` Fold cover 3-column tile card (`~85dp` inner width per tile).
- **Implementation note (`PortfolioScreen.kt:228`):** Update the YTD loading shimmer condition from `title == R.string.pnl_ytd && yearLoading` to `title == R.string.pnl_col_ytd_pnl && yearLoading`.
- Unrelated explanatory prose that describes the *concept* of year-to-date or since-open calculation (`pnl_basis_caption`, `pnl_footnote`, `pnl_ytd_excludes`, `pnl_empty_body`) is **not** a UI column/tile label and stays unchanged.

### 2.3 Holdings Section Header (`持仓明细` + `Edit` Button)

Directly above the sticky table header (`padding(start = inset, end = inset - 8.dp)`, `heightIn(min = 40.dp)`):
- **Left:** `HOLDINGS` / `持仓明细` (`12sp` SemiBold, `color.text.secondary`, tracking `+0.4sp` EN / `0` CJK).
- **Right (`!edit && rows.isNotEmpty()`):** **`Edit` / `编辑`** button (`testTag("pnlEditColumns")`):
  - Leading `14dp` sliders/columns vector icon + `4dp` gap + `Edit` / `编辑` (`13sp` SemiBold, `color.accent.interactive`).
  - Touch target: `heightIn(min = 48.dp)`, `padding(horizontal = 8.dp)`, `contentDescription = "Edit columns"` / `"编辑持仓明细列"`.
  - Visual style matches `PositionCard.kt:65` (`Edit` in `p.accent`). Placing it on the `持仓明细` section header keeps it directly attached to the table it edits, avoids collision with two-pane's `×` button, and distinguishes it clearly from the overflow menu's `Edit Positions` / `编辑持仓`.

### 2.4 Sticky Table Header & Frozen `代码` Column

The table spans **full viewport width** (`Modifier.fillMaxWidth()`, no outer horizontal margin on the `LazyColumn` table items — outer `inset` padding applies to the summary, section header, and footnote items, while table header and table rows go edge-to-edge so scrolling data flows cleanly to the screen edge).

```
┌────────────┬───────────────────────────────────────────────────────────────┐
│  FROZEN    │  HORIZONTAL SCROLL REGION (shared ScrollState hScroll)        │
├────────────┼───────────────────────────────────────────────────────────────┤
│ 代码       │   持股数量 │     均价 │     价格 │ 持仓市值 ▾ │   当日盈亏 │ … │  ← stickyHeader (44dp)
├────────────┼───────────────────────────────────────────────────────────────┤
│ VOO        │        25 │  $512.30 │  $669.37 │ $16,734.25 │   -$253.00 │ … │  ← row (min 56dp)
│────────────┼───────────────────────────────────────────────────────────────┤
│ NVDA       │       100 │  $118.40 │  $138.81 │ $13,881.00 │   +$384.00 │ … │
│────────────┼───────────────────────────────────────────────────────────────┤
│ AAPL       │        40 │  $228.50 │  $245.10 │  $9,804.00 │    +$56.00 │ … │
│ 2/10 开仓   │           │          │          │            │            │   │
└────────────┴───────────────────────────────────────────────────────────────┘
             ▲
             0.5dp divider (1dp + 6dp right-side shadow gradient when hScroll.value > 0)
```

**Header styling (`heightIn(min = 44.dp)`, sticky via `LazyColumn` `stickyHeader`):**
- Background: opaque `color.bg.canvas` (`#000000` dark / `#FFFFFF` light) so scrolling rows never bleed through behind the sticky header.
- **Frozen `代码` / `Symbol` header cell (locked & gray):**
  - Subtle gray surface tint: **`#141416`** (dark) / **`#F2F2F7`** (light) inside the header cell, distinguishing it visually as locked/pinned.
  - Label color: **`color.text.tertiary`** (`#636366` dark / `#8E8E93` light) when unsorted; **`color.text.secondary`** (`#8E8E93` dark / `#6C6C70` light) + `▴`/`▾` indicator when actively sorted by `symbol` (stays distinctly gray/locked compared to active movable headers in bright `color.text.primary`).
- **Movable column header cells:**
  - Background: `color.bg.canvas`.
  - Label color: `color.text.secondary` (`#8E8E93` dark / `#6C6C70` light) when unsorted; **`color.text.primary`** (`#FFFFFF` dark / `#000000` light) + `▴`/`▾` indicator when actively sorted.
  - Typography: `11sp` SemiBold, up to `2` lines (`maxLines = 2`, `TextOverflow.Ellipsis`), horizontal alignment matching its data column (right-aligned for all movable numeric columns).
  - **Sort indicator layout:** Render the sort indicator (`▴` or `▾`, `10sp`) as a non-shrinking trailing sibling inside the header `Row` (`Spacer(2.dp)` + `Text(indicator, softWrap = false)`), with the column title taking `Modifier.weight(1f, fill = false)`. This guarantees the `▴`/`▾` arrow is **never clipped or ellipsized** even if a column is resized down to `minWidthDp`.
  - **Column boundary divider tick:** Between adjacent header cells (at the right edge of every visible column, including the trailing edge of the last column), draw a centered **`1dp × 16dp`** vertical tick in `color.divider.hairline` (`#262628` dark / `#E5E5EA` light) to afford column boundaries and divider resizing without adding vertical gridlines across data rows.
- Bottom hairline under sticky header: `0.5dp` `color.divider.hairline`.

**Data rows (`heightIn(min = 56.dp)`):**
- Keep existing `56dp` row height (`pnl.md` §7.2) with `heightIn(min = 56.dp)` so `1.3×` font scale grows vertically rather than clipping.
- Frozen `symbol` cell background: opaque `color.bg.canvas` (same as rows, keeping ticker symbols crisp `16sp` Bold `color.text.primary`), bounded on the right by a continuous vertical `0.5dp` `color.divider.hairline`.
- **Frozen scroll shadow:** When `hScroll.value > 0`, draw a `6dp`-wide horizontal fade gradient immediately to the right of the frozen boundary (overlaid on top of the scrollable region, `pointerInput` pass-through):
  - Dark mode: `Color.Black.copy(alpha = 0.45f)` → `Color.Transparent` + `1dp` `#3A3A3C` boundary line.
  - Light mode: `Color.Black.copy(alpha = 0.12f)` → `Color.Transparent` + `1dp` `#D1D1D6` boundary line.
  - When `hScroll.value == 0`: shadow opacity is `0f` (flat `0.5dp` hairline).
- **Row click target:** Tapping **any** cell in a holding row (either the frozen `symbol` cell or any scrollable metric cell) navigates to `detail(h.ticker)` identically to v0.1.9. Attach `Modifier.clickable(interactionSource = rowInteraction, indication = ripple())` to the outer row container so a single full-width ripple spans both frozen and scrollable panes.
- Row separator: full-width `0.5dp` `color.divider.hairline` (`Rule()`).

### 2.5 Responsive Width Rules

| Window Class | Example Dimensions | Table Viewport Width | Summary Layout | Table Layout |
|---|---|---|---|---|
| **Fold Cover** | `345 × 840 dp` | `345 dp` (full-bleed, `14dp` inset) | Stacked (`Total Value` over 3 tiles) | Frozen `代码` + horizontal scroll |
| **Phone** | `393 × 852 dp` | `393 dp` (full-bleed, `16dp` inset) | Stacked | Frozen `代码` + horizontal scroll |
| **Two-Pane Inner Portrait** | `840 × 1100 dp` (`515dp` right pane) | `515 dp` (full-bleed in pane, `16dp` inset) | Stacked | Frozen `代码` + horizontal scroll |
| **Two-Pane Inner Landscape** | `1100 × 840 dp` (`739dp` right pane) | `739 dp` (full-bleed in pane, `16dp` inset) | Side-by-side (`0.8f` value + `1.4f` tiles) | Frozen `代码` + horizontal scroll |
| **Single-Pane Landscape** | `852 × 393 dp` | `852 dp` (full-bleed, `16dp` inset) | Side-by-side (`0.8f` value + `1.4f` tiles) | Frozen `代码` + horizontal scroll |

> **Consistency note — "Keep the current table layout" vs. "Unified Table Everywhere":**
> - In v0.1.9 (`PortfolioScreen.kt:76, 144–182`), the P&L screen only used a table layout at `maxWidth >= 600dp` (inner landscape / single-pane landscape), and switched to **headerless stacked holding cards** (ticker + shares/avg + per-row `GainTiles`) below `600dp` (Fold cover `345dp`, phone `393dp`, two-pane portrait `515dp`).
> - **"Keep the current table layout"** is preserved for the table's visual grammar and anatomy (`stickyHeader`, `56dp` min row height, `0.5dp` hairline `Rule()` separators, opaque `color.bg.canvas`, `tnum` typography, semantic gain/loss colors, summary block's `< 600dp` stacked vs `>= 600dp` side-by-side layout, footnote, and untouched `Edit Positions` `edit = true`).
> - **"Unified Table Everywhere"** is an **intentional change on `< 600dp`**: it replaces the v0.1.9 `< 600dp` stacked holding cards with that same table (horizontally scrollable with frozen `代码`). This is required because Round 8f removes the top-right `排序` / `Sort` button — making **header tap-to-sort** the sole sort control — and introduces **11 customizable split columns** (visibility, drag-reorder, drag-resize, frozen horizontal scroll), none of which can exist on headerless stacked cards.
> - **Confirmation:** Consistent with "keep the current table layout" understood as preserving the existing table's visual design and extending it to all screen widths; explicitly noted here as an intentional removal of the `< 600dp` stacked card variant.

---

## 3. Column Edit Sheet (`Edit` / `编辑`)

Tapping `Edit` / `编辑` in the `HOLDINGS` / `持仓明细` header opens a Material 3 `ModalBottomSheet` (`sheetMaxWidth = 540.dp`, `containerColor = Color(p.surface)`, `shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)`, drag handle in `color.sheet.grabber`, `testTag("pnlColumnSheet")`).

### 3.1 Sheet Anatomy

```
┌──────────────────────────────────────────────┐
│                     ───                      │  grabber (36×4dp)
│  编辑列                                 完成  │  20sp Bold | 15sp SemiBold accent
│  勾选显示列，点击箭头调整从左到右的顺序            │  12sp secondary
├──────────────────────────────────────────────┤
│  [✓]  代码 · 已固定                     🔒   │  52dp · ALL GRAY, checkbox disabled, locked
├──────────────────────────────────────────────┤
│  [✓]  持股数量                        ↑   ↓  │  52dp · ↑ disabled (cannot pass locked 代码)
│  [✓]  均价                            ↑   ↓  │  52dp
│  [✓]  价格                            ↑   ↓  │  52dp
│  [✓]  持仓市值                        ↑   ↓  │  52dp
│  [✓]  当日盈亏                        ↑   ↓  │  52dp
│  [✓]  当日%                           ↑   ↓  │  52dp
│  [✓]  YTD盈亏                         ↑   ↓  │  52dp
│  [✓]  YTD%                            ↑   ↓  │  52dp
│  [✓]  开仓盈亏                        ↑   ↓  │  52dp
│  [✓]  开仓%                           ↑   ↓  │  52dp · ↓ disabled (last item)
├──────────────────────────────────────────────┤
│                  恢复默认                     │  48dp TextButton, accent
└──────────────────────────────────────────────┘
```

### 3.2 Row Behavior & Rules

1. **Row 0 — `代码` / `Symbol` (Locked & Gray):**
   - Always pinned at index `0`.
   - **Checkbox:** Checked and **disabled** (`enabled = false`), tinted muted gray (`color.text.tertiary`: `#636366` dark / `#8E8E93` light).
   - **Label:** `代码` / `Symbol` (`15sp` Medium, `color.text.tertiary`) followed by subtle muted tag `已固定` / `Locked` (`11sp` Medium, `color.text.tertiary` on `color.bg.surfaceElevated` at `60%` alpha, `4dp` radius, `padding(horizontal = 5.dp, vertical = 1.dp)`).
   - **Trailing control:** `16dp` padlock icon in `color.text.tertiary` centered in the trailing control slot (no active up/down buttons).
   - **Row tap:** No-op (does not toggle visibility).
2. **Rows `1..10` — Movable Columns (in current persisted `order`, including hidden columns):**
   - **Checkbox (`48 × 48 dp` target):** Toggles visibility (`id in hidden`). Checked fill `color.accent.interactive`, unchecked border `color.text.secondary`. Tapping the row's label area also toggles the checkbox for ergonomics.
   - **Label:** Full column name (`15sp` Medium; `color.text.primary` when visible, `color.text.secondary` when unchecked/hidden).
   - **Up button (`↑`, `44 × 48 dp` target, `testTag("pnlColUp_${col.id}")`):** Moves column **up 1 slot in the list = 1 slot further left in the table**.
     - Disabled (`enabled = false`, icon tint `color.text.tertiary` at `0.30f` alpha) at **`index == 1`** (cannot move above locked `symbol` at index `0`).
   - **Down button (`↓`, `44 × 48 dp` target, `testTag("pnlColDown_${col.id}")`):** Moves column **down 1 slot in the list = 1 slot further right in the table**.
     - Disabled (`enabled = false`, `0.30f` alpha) at **`index == order.lastIndex`** (`index == 10`).
   - **Reordering hidden columns:** Hidden columns stay in `order` at their current positions so re-checking a column restores it in place, and up/down moves across all 10 movable positions predictably.
   - **Hiding all movable columns:** Permitted — `symbol` stays visible so the table is never empty, and the `Edit` / `编辑` button remains accessible to re-enable columns.
   - **Hiding the active sort column:** Automatically triggers the sort fallback rule (§5.4).
   - **Animation & haptics:** `Modifier.animateItem(placementSpec = tween(180))` on list rows (skipped when system animators disabled); `HapticFeedbackType.TextHandleMove` on reorder.
3. **Instant Persistence & Reset:**
   - Every checkbox toggle and `↑`/`↓` tap immediately calls `app.store.updatePnlTable { ... }`. The table behind the sheet updates live.
   - `Done` / `完成`, system Back, scrim tap, or swipe-down dismisses the sheet without data loss.
   - **`Reset to Default` / `恢复默认`** footer button (`testTag("pnlColReset")`): resets `PnlTablePrefs` to `PnlTablePrefs()` (default 11-column order, all visible, default widths, default sort `market_value` desc), fires `HapticFeedbackType.LongPress`, and keeps the sheet open so the user sees the restored state.

---

## 4. Direct-Manipulation Gestures & Disambiguation

Three distinct interactions share the sticky header bar, plus horizontal table scrolling and vertical page scrolling. Disambiguation relies on **two orthogonal axes**: **spatial hit zone** (column interior vs. right-edge divider) and **temporal hold vs. motion** (`400ms` stationary hold vs. immediate movement `>= touchSlop`).

### 4.1 Spatial Hit-Zone Map (Sticky Header Row)

For visible columns `C_0 (symbol), C_1, ..., C_k` with rendered pixel edges `[left_i, right_i]` in the sticky header coordinate space:

```
  |<--------- symbol (W_0) --------->|<--------- C_1 (W_1) --------->|<--------- C_2 (W_2) --------->|
  |        Interior_0          | Div_0 |       Interior_1      | Div_1 |       Interior_2      | Div_2 |
  |<------ W_0 - 10dp -------->|<-20dp->|<---- W_1 - 20dp ---->|<-20dp->|<---- W_2 - 20dp ---->|<-20dp->
                                   ▲                               ▲                               ▲
                           rightEdge(0)                    rightEdge(1)                    rightEdge(2)
```

- **Divider hit zone `Div_i` (`i = 0..k`)**: `[right_i - 10.dp .. right_i + 10.dp]` (`20dp` total width centered on the right edge of column `i`). Dragging `Div_i` always resizes **column `i`** (the column to the left of the divider). For the last visible column `C_k`, `Div_k` spans `[right_k - 12.dp .. right_k + 12.dp]` inside the trailing padding so the last column is equally easy to resize.
- **Header interior `Interior_i`**: Remainder of column `i` outside its left/right `10dp` divider zones. Even on the narrowest column (`shares`, `minWidthDp = 52dp`), `Interior_i` is at least `52 - 20 = 32dp` wide.
- **Coordinate conversion for scrolled columns (`i >= 1`):** `contentX = pointerX - frozenWidthPx + hScroll.value`. Checking `Div_0` (around `pointerX = frozenWidthPx`) happens in viewport space **first** (priority over `C_1`'s left edge when `hScroll.value > 0` so resizing frozen `symbol` always works even while scrolled!).

### 4.2 Exact Thresholds & State Transitions

| Gesture | Region | Trigger Condition | Thresholds | Visual Feedback | Haptics | Scroll Lock | Save Timing |
|---|---|---|---|---|---|---|---|
| **Vertical scroll** | Anywhere on header/rows | `\|dy\| >= touchSlop` and `\|dy\| > \|dx\|` before `longPressTimeout` | `touchSlop = viewConfiguration.touchSlop` (`8dp`) | Standard `LazyColumn` vertical scroll | None | `LazyColumn` claims | None |
| **Horizontal table scroll** | Anywhere in scrollable header/rows | `\|dx\| >= touchSlop` and `\|dx\| >= \|dy\|` before `longPressTimeout` | `touchSlop = 8dp` | Smooth `hScroll` motion; frozen `symbol` gains `6dp` shadow at `hScroll.value > 0` | None | `HorizontalScroll` claims | None |
| **Tap → Sort** | **Entire width** of column `i` (including quick tap on `Div_i`!) | Pointer down → up with duration `< longPressTimeout` AND total travel `< touchSlop` | `< 400ms`, `< 8dp` | Standard ripple; header activates & shows `▴`/`▾`; rows re-sort immediately | None | None | **Immediate** DataStore write |
| **Long-press header → Drag Reorder** | Movable `Interior_i` (`i >= 1`) | Pointer stays pressed & stationary (`< touchSlop`) for `longPressTimeout` | `longPressTimeout = viewConfiguration.longPressTimeoutMillis.coerceIn(300L, 500L)` (**`400ms`** default) | 1. Floating ghost chip (`p.elevated` fill, `1dp` `p.accent` border, `8dp` radius, `8dp` shadow) follows finger `x`.<br>2. Source header dims to `0.25f` alpha.<br>3. **`2.5dp` vertical `p.accent` insertion bar** marks drop slot (clamped to slots `1..k`, never left of `symbol`).<br>4. Auto-scrolls horizontally when finger enters `48dp` left (past frozen edge) or right viewport edge (`max 6dp/frame`). | `LongPress` on pickup;<br>`TextHandleMove` when target slot changes;<br>`TextHandleMove` on drop commit | Locks `hScroll` (`userScrollEnabled = false`) + consumes events on `Initial` pass; released in `finally` | **Single write on drop** (no-op if cancelled or dropped at original slot) |
| **Long-press locked `代码` interior** | `Interior_0` (`symbol`) | Pointer stays stationary for `longPressTimeout` | `400ms`, `< 8dp` | Does **not** lift or move. Subtle damped horizontal nudge (`±3dp`, `180ms`, skipped if animators off) + accessibility announcement (`"Symbol column is locked"` / `"代码列已固定，不可移动"`). | None (or single `LongPress` without pickup) | None | None |
| **Long-press divider → Drag Resize** | `Div_i` (`i = 0..k`, including `symbol` right edge) | Pointer stays pressed & stationary (`< touchSlop`) for `longPressTimeout` | `400ms`, `< 8dp` | 1. Divider becomes a **`2.5dp` `p.accent` vertical guide line** spanning the full visible table height (header + rows).<br>2. Live width badge pill (`e.g. 104 dp`, `10sp` SemiBold `p.text` on `p.elevated` pill with `1dp` `p.accent` border) floats centered above the divider.<br>3. Column `i` width updates **live** at 60/120fps, clamped to `[minWidthDp, effectiveMaxWidthDp]`. | `LongPress` on activation;<br>`TextHandleMove` **once** upon hitting `minWidthDp` or `maxWidthDp` boundary | Locks `hScroll` (`userScrollEnabled = false`) + consumes events on `Initial` pass; released in `finally` | **Single write on pointer up** (never write per frame; revert on cancel) |

### 4.3 Pointer-Input Implementation Blueprint

Key engineering invariants (matching Round 8e `DayChart.kt` & `EditWatchlist.kt` patterns):
1. **Stable `pointerInput` keys:** Key the header gesture modifier on `Unit` (or immutable table ID) and read current `visibleColumns`, `widthsDp`, `hScroll`, `tableViewportWidthPx`, and callbacks via `rememberUpdatedState(...)`. Never key `pointerInput` on live quote ticks or `widthsDp` (otherwise a 10s quote refresh or live resize tick would cancel the active drag!).
2. **Pre-activation wait loop (identical pattern to Round 8e §1.4):**
   ```kotlin
   awaitEachGesture {
       val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
       val hit = resolveHeaderHit(down.position.x, frozenWidthPx, hScroll.value, visibleColumns, widthsPx)
           ?: return@awaitEachGesture
       val timeout = viewConfiguration.longPressTimeoutMillis.coerceIn(300L, 500L)
       var movedPastSlop = false
       var releasedEarly = false
       val completedWait = withTimeoutOrNull(timeout) {
           while (true) {
               val ev = awaitPointerEvent(PointerEventPass.Main)
               val ch = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
               if (!ch.pressed) { releasedEarly = true; return@withTimeoutOrNull false }
               if ((ch.position - down.position).getDistance() >= viewConfiguration.touchSlop) {
                   movedPastSlop = true
                   return@withTimeoutOrNull false
               }
               val fin = awaitPointerEvent(PointerEventPass.Final)
               if (fin.changes.any { it.isConsumed }) { movedPastSlop = true; return@withTimeoutOrNull false }
           }
       }
       // 1) Quick tap -> Sort (even if landed in divider hit zone)
       if (releasedEarly && !movedPastSlop) {
           latestOnTapSort(hit.column)
           return@awaitEachGesture
       }
       // 2) Moved before timeout -> Horizontal or vertical scroll owns it; do nothing
       if (movedPastSlop || completedWait != null) return@awaitEachGesture

       // 3) Timeout elapsed stationary -> Activate Resize or Reorder
       when (hit.kind) {
           HitKind.DIVIDER -> runResizeLoop(down.id, hit.column, down.position.x)
           HitKind.INTERIOR -> {
               if (hit.column.locked) {
                   triggerLockedFeedback()
               } else {
                   runReorderLoop(down.id, hit.column, down.position.x)
               }
           }
       }
   }
   ```
3. **Scroll locking & `finally` guarantee:** Both `runResizeLoop` and `runReorderLoop` set `activeGesture = ActiveGesture.Resize(...)` / `ActiveGesture.Reorder(...)` (which flips `hScroll` `enabled = (activeGesture == null)`) inside `try { ... } finally { activeGesture = null }`, consuming pointer changes on `PointerEventPass.Initial` until `!change.pressed` or cancellation.
4. **Auto-scroll during drag-reorder:** While `activeGesture is ActiveGesture.Reorder`, a `LaunchedEffect(activeGesture)` loop uses `withFrameMillis` (running **only** while finger is dragging — **0 frames when idle**) to scroll `hScroll` when `fingerX` enters `[frozenWidthPx .. frozenWidthPx + 48.dp]` (scroll left) or `[viewportWidthPx - 48.dp .. viewportWidthPx]` (scroll right), updating the target drop slot immediately.
5. **Reordering updates full 11-column `order`:** When visible movable column `A` is dragged to drop before visible column `B` (or after the last visible column), move `A` in the full persisted `order` list to the exact slot immediately before `B` (or immediately after the last visible column), keeping hidden columns' relative order intact and keeping `symbol` fixed at index `0`.

---

## 5. Sorting Rules & Migration from Top-Right `排序` Button

### 5.1 Header Tap-to-Sort Contract

- **Tap an inactive column header `C`:** `sortColumn = C.id`, **`sortAscending = true`** (displays **`▴`**).
- **Tap the active column header `C`:** `sortAscending = !sortAscending` (toggles **`▴` ↔ `▾`**).
- **Persistence:** Immediately persisted to DataStore (`pnlTable.v1`). Reloading the P&L screen or restarting the app restores the exact column and direction.
- **All 11 columns are sortable** (including locked `symbol` and all 6 `$`/`%` P&L columns).

### 5.2 Comparator Rules

For each column `id`, extract the sort key from `Holding`:

| Column `id` | Sort Key | Type |
|---|---|---|
| `symbol` | `h.ticker.symbol.uppercase(Locale.ROOT)` | `String` (never null) |
| `shares` | `h.position.shares` | `Double` |
| `avg_cost` | `h.position.avgCost` | `Double` |
| `price` | `h.mark.mark` | `Double?` |
| `market_value` | `h.mark.value` | `Double?` |
| `today_pnl` | `h.today?.amount` | `Double?` |
| `today_pct` | `h.today?.percent` | `Double?` |
| `ytd_pnl` | `h.ytd?.amount` | `Double?` |
| `ytd_pct` | `h.ytd?.percent` | `Double?` |
| `open_pnl` | `h.open?.amount` | `Double?` |
| `open_pct` | `h.open?.percent` | `Double?` |

1. **Nulls ALWAYS last** (in both ascending and descending order): rows where the sort key is `null` (or non-finite `NaN`) always appear below rows with valid numeric values.
2. **Numeric order:** Standard signed comparison (`-1,389.00 < -114.00 < 0.00 < +33.00 < +384.00` ascending; reversed descending).
3. **Deterministic tie-breaker:** Secondary comparison is always **`h.ticker.symbol.uppercase(Locale.ROOT)` ascending**, ensuring stable row ordering across live quote refreshes and identical metric values (e.g., multiple rows with missing YTD or identical `0.00%`).

### 5.3 Removal of Top-Right `排序` Button & Migration

- **Current v0.1.9 behavior (`PortfolioScreen.kt:57–91`):**
  - Top-right `TextButton` labeled `Sort` / `排序` opens a 5-item `DropdownMenu` (`Market value`, `Today`, `YTD`, `Since Open`, `Symbol`).
  - Default sort was index `0` (`Market value` / `持仓市值`) **descending** (`ascending = false`), stored only in `rememberSaveable` (ephemeral session state, **never persisted to DataStore**).
- **Round 8f changes:**
  1. **Remove** `sortMenu`, `sort`, `ascending`, `sortKeys`, `choose()`, and the top-right `TextButton` + `DropdownMenu` from `PortfolioScreen.kt`.
  2. **Fresh / upgraded default:** **`market_value` descending (`持仓市值 ▾` / `Mkt Value ▾`)**.
     - *Rationale:* Preserves the exact v0.1.9 default ordering (largest holding first, per [pnl.md](pnl.md) §6.3) and immediately surfaces a visible `▾` header indicator on first launch so users discover tap-to-sort without needing a tooltip.
     - *Note:* If a user taps `代码` / `Symbol`, it sorts `代码 ▴` (ascending) and saves immediately; tapping again sorts `代码 ▾`.
  3. **Migration:** Because v0.1.9 had no DataStore key for P&L sort, upgrading from v0.1.9 sees `pnlTable.v1 == null` and cleanly initializes `PnlTablePrefs()` (`sortColumn = "market_value"`, `sortAscending = false`). Any stale `rememberSaveable` Bundle entry from process death is discarded automatically when those `rememberSaveable` variables are removed.
  4. **Legacy index map (reference only, if any external/test helper passes old indices `0..4`):**
     `0 → market_value` (desc), `1 → today_pnl` (desc), `2 → ytd_pnl` (desc), `3 → open_pnl` (desc), `4 → symbol` (asc).

### 5.4 Hidden Sort Column Fallback

If the user hides the currently active `sortColumn` via the Column Edit Sheet (or a persisted preference marks `sortColumn` as hidden):
- Automatically reset sort to **`market_value` descending** if `market_value` is visible;
- Otherwise fall back to **`symbol` ascending** (`symbol` is guaranteed always visible).
This ensures the table never sorts silently by an invisible column with no `▴`/`▾` indicator.

---

## 6. Numeric Cell Auto-Shrink & Overflow Ladder

Numeric cells are strictly **single-line** (`maxLines = 1`, `softWrap = false`, `fontFeatureSettings = "tnum"`). To keep cells legible when numbers are large or columns are narrowed — with **zero multi-pass relayout loops and zero idle frames** — compute display text and font size synchronously via `TextMeasurer` inside `BoxWithConstraints`:

### 6.1 Three-Tier Fit Ladder

Let `availableWidthPx = constraints.maxWidth` (already inside the cell's `8dp` horizontal padding), `baseSp` = column's base font size (`13.5sp` or `13.0sp`), and **`minSp = 9.5sp`** (matches `tokens.json` smallest readable numeric size `widgetPercentCompact = 9.5sp`).

1. **Tier 1 — Auto-Shrink Full Value (`baseSp` → `9.5sp`, step `0.5sp`):**
   - Measure full formatted string (e.g. `+$12,345.67`, `1,250.5`, `+28.45%`) at `baseSp, baseSp - 0.5, ..., 9.5sp`.
   - Select the **largest** `sp` whose `TextMeasurer.measure(...).size.width <= availableWidthPx`.
   - If it fits at `>= 9.5sp`, render the full exact value at that size. Done!

2. **Tier 2 — Locale-Aware Compaction (re-measured `baseSp` → `9.5sp`):**
   - Triggered **only** when the full string still overflows `availableWidthPx` at `9.5sp`.
   - Produce a compacted string based on column type and `LocalAppLocale.current`:
     - **Dollar columns (`market_value`, `today_pnl`, `ytd_pnl`, `open_pnl`):**
       - `|v| >= 100,000,000` (`zh-CN`): `money(v / 100_000_000, currency, signed, 2) + "亿"` (e.g., `+$1.24亿`); (`en`, `|v| >= 1,000,000,000`): `B`, `|v| >= 1,000,000`: `M` (`+$1.24M`).
       - `|v| >= 10,000` (`zh-CN`): `money(v / 10_000, currency, signed, 2) + "万"` (e.g., `$12.35万`, `+$1.41万`).
       - `|v| >= 1,000` (`en`): `>= 100,000` → `1` decimal `K` (`+$123.4K`); `>= 1,000` → `2` decimals `K` (`+$16.73K`).
       - `|v| >= 1,000` (`zh-CN`, `< 10,000`): drop cents (`money(v, currency, signed, 0)`, e.g., `+$3,927`).
     - **Avg Cost & Price (`avg_cost`, `price`):**
       - First drop fractional decimals (`digits = 0`, e.g., `$725,400`); if still overflows at `9.5sp`, apply the `K`/`M` (`en`) or `万`/`亿` (`zh-CN`) rule above.
     - **Share count (`shares`):**
       - First progressively trim fractional precision (`max 4 → 2 → 0` decimals); if integer shares `>= 10,000` still overflow at `9.5sp`, compact (`12.5K` in `en`, `1.25万` in `zh-CN`).
     - **Percent columns (`today_pct`, `ytd_pct`, `open_pct`):**
       - Already drops decimals at `|p| >= 1,000` (`+1,234%`). If still overflowing at `9.5sp`, drop decimals at `|p| >= 100` (`+123%`) or compact at `|p| >= 10,000` (`+12K%`).
   - Re-measure the compacted string from **`baseSp` down to `9.5sp`** in `0.5sp` steps so the compacted label renders at a crisp, larger readable size!

3. **Tier 3 — Hard Safety Backstop (`9.5sp` + `TextOverflow.Ellipsis`):**
   - If even the Tier 2 compacted string overflows `availableWidthPx` at `9.5sp` (e.g., extreme `fontScale = 2.0×` at minimum `52dp` width or trillion-scale test fixture), render at **`9.5sp`** with **`overflow = TextOverflow.Ellipsis`** and `Modifier.clipToBounds()`.
   - Never clip mid-digit silently without ellipsis, never bleed into adjacent columns, and **always expose the full uncompacted exact value in TalkBack `semantics.contentDescription`**.

### 6.2 Worked Auto-Shrink Examples (at `fontScale = 1.0×`)

| Column | Cell Width (Inner) | Raw Value | Rendered Output | Font Size | Tier |
|---|---:|---|---|---:|---|
| `market_value` | `96dp` (`80dp`) | `$16,734.25` | `$16,734.25` | `13.5sp` | Tier 1 (base) |
| `market_value` | `72dp` (`56dp`, min) | `$16,734.25` | `$16,734.25` | `10.0sp` | Tier 1 (auto-shrunk) |
| `market_value` | `72dp` (`56dp`, min) | `$1,234,567.89` | `$1.23M` (en) / `$123.46万` (zh) | `13.5sp` / `11.5sp` | Tier 2 (compacted) |
| `today_pnl` | `68dp` (`52dp`, min) | `+$384.00` | `+$384.00` | `11.5sp` | Tier 1 (auto-shrunk) |
| `shares` | `52dp` (`36dp`, min) | `12.345678` | `12.35` | `12.0sp` | Tier 2 (decimal trim) |

---

## 7. DataStore Persistence Schema, Validation & Normalization

### 7.1 DataStore Key & Kotlin Schema

Add to `MarketStore.kt` (alongside `positions.v1` and `yearEndCloses.v1`, using the existing `codec = Json { ignoreUnknownKeys = true }`):

- **Key:** `stringPreferencesKey("pnlTable.v1")`
- **`MarketState` field:** `val pnlTable: PnlTablePrefs = PnlTablePrefs()`
- **`MarketStore` API:**
  ```kotlin
  suspend fun updatePnlTable(transform: (PnlTablePrefs) -> PnlTablePrefs) {
      data.edit { prefs ->
          val current = prefs.readPnlTable()
          val next = transform(current).normalized()
          if (next != current) prefs[pnlTableKey] = codec.encodeToString(next)
      }
  }
  ```

```kotlin
@Serializable
enum class PnlColumn(
    val id: String,
    val locked: Boolean = false,
    val defaultWidthDp: Int,
    val minWidthDp: Int,
    val maxWidthDp: Int,
) {
    SYMBOL("symbol", locked = true, defaultWidthDp = 76, minWidthDp = 64, maxWidthDp = 132),
    SHARES("shares", defaultWidthDp = 72, minWidthDp = 52, maxWidthDp = 140),
    AVG_COST("avg_cost", defaultWidthDp = 80, minWidthDp = 60, maxWidthDp = 148),
    PRICE("price", defaultWidthDp = 78, minWidthDp = 60, maxWidthDp = 148),
    MARKET_VALUE("market_value", defaultWidthDp = 96, minWidthDp = 72, maxWidthDp = 180),
    TODAY_PNL("today_pnl", defaultWidthDp = 92, minWidthDp = 68, maxWidthDp = 180),
    TODAY_PCT("today_pct", defaultWidthDp = 72, minWidthDp = 56, maxWidthDp = 132),
    YTD_PNL("ytd_pnl", defaultWidthDp = 96, minWidthDp = 72, maxWidthDp = 180),
    YTD_PCT("ytd_pct", defaultWidthDp = 76, minWidthDp = 56, maxWidthDp = 132),
    OPEN_PNL("open_pnl", defaultWidthDp = 96, minWidthDp = 72, maxWidthDp = 180),
    OPEN_PCT("open_pct", defaultWidthDp = 76, minWidthDp = 56, maxWidthDp = 132);

    companion object {
        val defaultOrder: List<String> = entries.map { it.id }
        val byId: Map<String, PnlColumn> = entries.associateBy { it.id }
    }
}

@Serializable
data class PnlTablePrefs(
    val version: Int = 1,
    val order: List<String> = PnlColumn.defaultOrder,
    val hidden: Set<String> = emptySet(),
    val widthsDp: Map<String, Int> = emptyMap(),
    val sortColumn: String = PnlColumn.MARKET_VALUE.id,
    val sortAscending: Boolean = false,
) {
    fun widthDp(column: PnlColumn): Int =
        (widthsDp[column.id] ?: column.defaultWidthDp).coerceIn(column.minWidthDp, column.maxWidthDp)

    fun visibleColumns(): List<PnlColumn> =
        order.mapNotNull { PnlColumn.byId[it] }.filter { it.locked || it.id !in hidden }
}
```

**Sample serialized JSON (user hid `avg_cost`, moved `today_pct` left, widened `market_value` to `116dp`, sorted `today_pct` desc):**
```json
{
  "version": 1,
  "order": ["symbol","today_pct","shares","avg_cost","price","market_value","today_pnl","ytd_pnl","ytd_pct","open_pnl","open_pct"],
  "hidden": ["avg_cost"],
  "widthsDp": {"market_value": 116},
  "sortColumn": "today_pct",
  "sortAscending": false
}
```

### 7.2 Validation, Normalization & Forward-Compatibility Rules

Run `PnlTablePrefs.normalized()` on **every DataStore read AND every write**:

1. **Decode safety:** `runCatching { codec.decodeFromString<PnlTablePrefs>(raw) }.getOrDefault(PnlTablePrefs())`. Corrupt/truncated JSON never throws or crashes the app.
2. **Unknown IDs:** Strip any ID not in `PnlColumn.byId` from `order`, `hidden`, and `widthsDp`.
3. **Locked `symbol` invariants:**
   - Always remove `"symbol"` from `hidden` (`hidden - "symbol"`).
   - Always remove `"symbol"` from any position in `order` and **prepend `"symbol"` at index `0`**.
4. **Complete, deduplicated `order`:**
   - Deduplicate `order` preserving first occurrence.
   - Append any missing IDs from `PnlColumn.defaultOrder` in their default relative order so `order.size == 11` always holds (forward-compatible when future versions add columns: new columns automatically appear visible at the end).
5. **Width clamping & sparsity:**
   - Clamp every `widthsDp[id]` to `col.minWidthDp..col.maxWidthDp`.
   - Omit entries equal to `col.defaultWidthDp` (keeps JSON compact and lets future default-width refinements apply to untouched columns).
6. **Sort validity:**
   - If `sortColumn !in PnlColumn.byId` or `sortColumn in normalizedHidden`:
     - If `"market_value" !in normalizedHidden` → `sortColumn = "market_value"`, `sortAscending = false`.
     - Else → `sortColumn = "symbol"`, `sortAscending = true`.
7. **Version field:** Always normalize `version = 1`. Unknown future JSON keys are ignored by `ignoreUnknownKeys = true`.

---

## 8. Accessibility & Performance Invariants

### 8.1 TalkBack & Switch Access

- **Header cells (`Modifier.semantics(mergeDescendants = true)`):**
  - `role = Role.Button`
  - `contentDescription` (using the column's single `R.string.pnl_col_*` label):
    - Sorted asc: `"{Label}, sorted ascending"` / `"{Label}，升序排列"`
    - Sorted desc: `"{Label}, sorted descending"` / `"{Label}，降序排列"`
    - Unsorted: `"{Label}, not sorted"` / `"{Label}，未排序"`
    - Locked `symbol` appends `", locked"` / `"，已固定"`.
  - **`customActions`** (full non-drag parity for reorder, resize, and hide):
    - Movable header `C` (at visible movable index `m` of `0..M-1`):
      - If `m > 0`: `"Move column left"` / `"向左移动列"`
      - If `m < M - 1`: `"Move column right"` / `"向右移动列"`
      - `"Hide column"` / `"隐藏列"`
      - If `width < maxWidthDp`: `"Widen column"` / `"加宽列"` (`+16dp`, clamped)
      - If `width > minWidthDp`: `"Narrow column"` / `"缩窄列"` (`-16dp`, clamped)
    - Locked `symbol` header:
      - Only `"Widen column"` / `"加宽列"` and `"Narrow column"` / `"缩窄列"` (never Move or Hide).
- **Edit Columns Sheet:**
  - `symbol` row: `"Symbol, locked, always first and visible"` / `"代码，已固定，始终在最左侧显示"`.
  - Movable row `Up` / `Down` buttons: `"Move {Label} left"` / `"将{Label}左移"` and `"Move {Label} right"` / `"将{Label}右移"`, `48dp` min touch height.
- **Holding Rows:**
  - Merged row semantics announce ticker, exact shares, exact avg cost, price, market value, and full uncompacted `Today P&L` / `YTD P&L` / `Since open` `$` and `%` (using the single `pnl_col_*` labels) with direction words (`up`/`down`, `盈利`/`亏损`) and `unavailable` / `暂无数据` for `—`.
- **Large Font Scale (`1.3×`):**
  - Header `heightIn(min = 44.dp)` and data rows `heightIn(min = 56.dp)` expand vertically as needed; numeric cells fit cleanly via §6 Auto-Shrink without vertical or horizontal clipping.

### 8.2 `0 fps` Idle-Redraw Invariant

- **Shared `ScrollState`:** Create a single `val hScroll = rememberScrollState()` in `PortfolioScreen` and attach `Modifier.horizontalScroll(hScroll, enabled = activeGesture == null)` to the scrollable `Row` in the sticky header AND in every visible holding row. Because Compose reads `hScroll.value` directly in layout/draw without observers or coroutines, all rows stay pixel-locked to the header with **0 idle frames**.
- **Zero idle coroutines:** Drag auto-scroll `LaunchedEffect` runs strictly while `activeGesture is ActiveGesture.Reorder`. Locked-header nudge runs strictly on a locked long-press event. No shimmer runs once quotes and year-end closes have loaded.
- **`IdleRedrawTest.kt` gate:** `measure("pnl")` must continue to record **`0` frames rendered** over 8,000 ms on the P&L screen (default, sorted, and horizontally scrolled states).

---

## 9. Strings (`en` / `zh-CN`)

### 9.1 New & Updated String Resources (Single Resource Per Label)

Each column/metric label is defined in **exactly ONE string resource (`pnl_col_*`)** and reused across table headers, sort indicators, Column Edit Sheet rows, TalkBack announcements, and — for `today_pnl`, `ytd_pnl`, and `open_pnl` — the summary `GainTiles` card (`PortfolioScreen.kt:225`). No `_full` or separate tile duplicates are defined.

| Key | `en` | `zh-CN` | Reused Surfaces |
|---|---|---|---|
| `pnl_col_symbol` | `Symbol` | `代码` | Table header, Edit Sheet, Sort & TalkBack |
| `pnl_col_shares` | `Shares` | `持股数量` | Table header, Edit Sheet, Sort & TalkBack |
| `pnl_col_avg_cost` | `Avg Cost` | `均价` | Table header, Edit Sheet, Sort & TalkBack |
| `pnl_col_price` | `Price` | `价格` | Table header, Edit Sheet, Sort & TalkBack *(replaces `pnl_price`)* |
| `pnl_col_market_value` | `Mkt Value` | `持仓市值` | Table header, Edit Sheet, Sort & TalkBack |
| `pnl_col_today_pnl` | `Today P&L` | `当日盈亏` | Table header, Edit Sheet, Sort, TalkBack **& Summary `GainTiles` Tile 1** |
| `pnl_col_today_pct` | `Today %` | `当日%` | Table header, Edit Sheet, Sort & TalkBack |
| `pnl_col_ytd_pnl` | `YTD P&L` | `YTD盈亏` | Table header, Edit Sheet, Sort, TalkBack **& Summary `GainTiles` Tile 2** |
| `pnl_col_ytd_pct` | `YTD %` | `YTD%` | Table header, Edit Sheet, Sort & TalkBack |
| `pnl_col_open_pnl` | `Since open` | `开仓盈亏` | Table header, Edit Sheet, Sort, TalkBack **& Summary `GainTiles` Tile 3** |
| `pnl_col_open_pct` | `Since open %` | `开仓%` | Table header, Edit Sheet, Sort & TalkBack |
| `pnl_edit_columns` | `Edit` | `编辑` | Holdings section header button |
| `pnl_edit_columns_title` | `Edit Columns` | `编辑列` | Column Edit Sheet title |
| `pnl_edit_columns_subtitle` | `Show, hide, or reorder columns left to right` | `勾选显示列，点击箭头调整从左到右的顺序` | Column Edit Sheet subtitle |
| `pnl_col_locked` | `Locked` | `已固定` | Locked `symbol` badge in Edit Sheet |
| `pnl_col_reset` | `Reset to Default` | `恢复默认` | Column Edit Sheet footer button |
| `pnl_a11y_edit_columns` | `Edit holdings columns` | `编辑持仓明细列` | Edit button contentDescription |
| `pnl_a11y_col_locked` | `Symbol column is locked` | `代码列已固定，不可移动` | Locked long-press announcement |
| `pnl_a11y_col_locked_row` | `Symbol, locked, always first and visible` | `代码，已固定，始终在最左侧显示` | Edit Sheet row 0 semantics |
| `pnl_a11y_sorted_asc` | `%1$s, sorted ascending` | `%1$s，升序排列` | Header semantics |
| `pnl_a11y_sorted_desc` | `%1$s, sorted descending` | `%1$s，降序排列` | Header semantics |
| `pnl_a11y_not_sorted` | `%1$s, not sorted` | `%1$s，未排序` | Header semantics |
| `pnl_a11y_move_left` | `Move %1$s left` | `将%1$s左移` | Edit Sheet ↑ & Header custom action |
| `pnl_a11y_move_right` | `Move %1$s right` | `将%1$s右移` | Edit Sheet ↓ & Header custom action |
| `pnl_a11y_hide_col` | `Hide column` | `隐藏列` | Header custom action |
| `pnl_a11y_widen_col` | `Widen column` | `加宽列` | Header custom action |
| `pnl_a11y_narrow_col` | `Narrow column` | `缩窄列` | Header custom action |
| `pnl_width_dp` | `%1$d dp` | `%1$d dp` | Live resize pill tooltip |

### 9.2 Removed / Retired Keys & Unchanged Prose Keys

- **Retired Sort menu keys:** **`pnl_sort`** (`Sort` / `排序`), **`pnl_sort_value`**, **`pnl_sort_today`**, **`pnl_sort_ytd`**, **`pnl_sort_open`**, **`pnl_sort_symbol`** — retired from `PortfolioScreen.kt` when the top-right Sort menu is removed (verify `tests/android/` before deleting XML entries).
- **Superseded legacy label keys (replaced by the unified single `pnl_col_*` resources):**
  - `pnl_today` → `pnl_col_today_pnl` (`Today P&L` / `当日盈亏`)
  - `pnl_ytd` → `pnl_col_ytd_pnl` (`YTD P&L` / `YTD盈亏`)
  - `pnl_since_open` → `pnl_col_open_pnl` (`Since open` / `开仓盈亏`)
  - `pnl_since_open_short` (unused)
  - `pnl_price` → `pnl_col_price` (`Price` / `价格`)
- **Existing keys reused unchanged (including explanatory conceptual prose — do NOT rewrite non-label prose):** `pnl_title`, `pnl_holdings`, `pnl_tag_opened_today`, `pnl_tag_opened_on`, `action_done`, `pnl_unavailable_a11y`, `pnl_up`, `pnl_down`, `pnl_basis_caption`, `pnl_footnote`, `pnl_ytd_excludes`, `pnl_empty_body`.

---

## 10. Test Plan

### 10.1 Test Tag Registry (for Reliable Instrumented Tests)

| Tag | Element |
|---|---|
| `pnlEditColumns` | `Edit` / `编辑` button on `HOLDINGS` / `持仓明细` section header |
| `pnlTableHeader` | Sticky header row container |
| `pnlHeader_${col.id}` | Individual column header cell (e.g., `pnlHeader_symbol`, `pnlHeader_market_value`, `pnlHeader_today_pct`) |
| `pnlDivider_${col.id}` | Right-edge resize divider anchor for `col.id` |
| `pnlScrollRow_${symbol}` | Scrollable data row container for holding `symbol` |
| `pnlCell_${symbol}_${col.id}` | Individual data cell (e.g., `pnlCell_NVDA_shares`, `pnlCell_NVDA_today_pct`) |
| `pnlColumnSheet` | Column Edit `ModalBottomSheet` container |
| `pnlColCheck_${col.id}` | Checkbox in Edit Sheet for `col.id` |
| `pnlColUp_${col.id}` | Move-up (further left) button in Edit Sheet |
| `pnlColDown_${col.id}` | Move-down (further right) button in Edit Sheet |
| `pnlColReset` | `Reset to Default` / `恢复默认` button in Edit Sheet |
| `pnlResizeGuide` | Live `2.5dp` accent guide line while resizing |
| `pnlDragGhost` | Floating lifted header chip while drag-reordering |

### 10.2 Unit Tests (`tests/android/unit/PnlTableTest.kt`)

1. **`defaultPrefsMatchRequiredOrderAndSort`**: Verifies 11 columns in exact default order (`symbol`, `shares`, `avg_cost`, `price`, `market_value`, `today_pnl`, `today_pct`, `ytd_pnl`, `ytd_pct`, `open_pnl`, `open_pct`), `hidden.isEmpty()`, `widthsDp.isEmpty()`, `sortColumn == "market_value"`, `sortAscending == false`.
2. **`normalizationEnforcesInvariantsAndResilience`**:
   - Unknown IDs in `order`, `hidden`, `widthsDp`, `sortColumn` are removed.
   - Duplicate IDs in `order` are deduplicated preserving first occurrence.
   - Missing known columns are appended in default order (`order.size == 11`).
   - `"symbol"` placed at index 5 and added to `hidden` is forced back to index `0` and removed from `hidden`.
   - Out-of-range widths (`-10`, `0`, `999`) clamp to `[minWidthDp, maxWidthDp]`.
   - Corrupt JSON string decodes safely to `PnlTablePrefs()`.
3. **`hidingActiveSortColumnFallsBackCleanly`**:
   - Hiding `today_pnl` while sorted by `today_pnl` falls back to `("market_value", false)`.
   - Hiding `market_value` while sorted by `market_value` falls back to `("symbol", true)`.
4. **`sortingCoversAllElevenColumnsWithNullsLastAndSymbolTieBreak`**:
   - Tests ascending & descending across all 11 columns using the worked portfolio + one unquoted holding (`mark == null`) + one missing-YTD holding (`ytd == null`) + one `$0` avgCost holding (`percent == null`) + two tied holdings.
   - Confirms nulls always sort last in both asc and desc, and ties break by `symbol` ascending.
5. **`dataStorePersistsVisibilityOrderWidthsAndSort`**:
   - Uses temporary `PreferenceDataStoreFactory` file; writes mutations via `MarketStore.updatePnlTable`; re-reads from a fresh `MarketStore` instance and asserts exact round-trip equality.
6. **`autoShrinkAndCompactionFormatting`**:
   - Verifies Tier 2 compaction rules for `en` (`K`/`M`/`B`), `zh-CN` (`万`/`亿`), fractional share decimal trimming, and percent compaction, plus zero/negative sign placement (`-$1.23M`, `-$12.35万`).

### 10.3 Instrumented Tests (`tests/android/instrumented/PnlTableDeviceTest.kt` & `IdleRedrawTest.kt`)

Run across **Fold cover (`345 × 840 dp`)** and **Fold inner (`1100 × 840 dp`)**, in both **`zh-CN`** and **`en`**:

1. **`noTopRightSortButtonAndDefaultTableRendersAllLocalesAndWidths`**:
   - Opens P&L at `345×840` and `1100×840`, in `zh-CN` and `en`.
   - Asserts `onNodeWithText("排序")` / `onNodeWithText("Sort")` **does not exist**.
   - Asserts `pnlEditColumns` is displayed.
   - Asserts `pnlHeader_symbol` is displayed at index 0, `pnlHeader_market_value` shows `▾`, and scrolling reveals all 11 headers (`pnlHeader_*`) with zero visual overflow (`!layout.hasVisualOverflow` on every numeric cell).
   - Verifies extreme-value holding (`shares = 10000`, `value = $12,345,678.90`) auto-shrinks / compacts with zero overflow.
2. **`editSheetVisibilityReorderLockedSymbolAndPersistence`**:
   - Taps `pnlEditColumns` → asserts `pnlColumnSheet` is displayed.
   - Asserts `pnlColCheck_symbol` is checked & **not enabled**; `pnlColUp_symbol` / `pnlColDown_symbol` do not exist; `pnlColUp_shares` (index 1) is **not enabled**.
   - Unchecks `pnlColCheck_avg_cost` → closes sheet → asserts `pnlHeader_avg_cost` does not exist.
   - Re-opens sheet, taps `pnlColUp_price` → asserts `pnlHeader_price.boundsInRoot.left < pnlHeader_shares.boundsInRoot.left` (moved further left).
   - Recreates `MainActivity` → asserts hidden `avg_cost` and new `price`-before-`shares` order persisted.
   - Opens sheet → taps `pnlColReset` → asserts all 11 columns restored in default order.
3. **`headerTapToSortAscDescAndPersistence`**:
   - Taps `pnlHeader_today_pct` → asserts `▴` shown and first row has smallest `today_pct` (`TSLA -2.11%`).
   - Taps `pnlHeader_today_pct` again → asserts `▾` shown and first row has largest `today_pct` (`NVDA +2.85%`).
   - Taps `pnlHeader_symbol` → asserts `▴` shown and first row is `AAPL`.
   - Recreates `MainActivity` → asserts `symbol ▴` persisted.
4. **`dragReorderHeaderMovesColumnAndRejectsLockedSymbol`**:
   - Long-presses `pnlHeader_market_value` (`500ms`) and drags left past `pnlHeader_price`, releases → asserts `pnlHeader_market_value` is now left of `pnlHeader_price` and persists across Activity recreate.
   - Long-presses `pnlHeader_symbol` (`500ms`) and drags right `120dp`, releases → asserts `pnlHeader_symbol` remains at index 0 (`boundsInRoot.left == initialLeft`).
5. **`dragResizeDividerUpdatesWidthClampsAndPersists`**:
   - Records `beforeWidth = pnlHeader_shares.boundsInRoot.width`.
   - Long-presses `pnlDivider_shares` (`500ms`), drags right `+48dp`, asserts `pnlResizeGuide` is displayed during drag, releases → asserts `afterWidth >= beforeWidth + 36dp` (within touch-slop/rounding tolerance) and persists across Activity recreate.
   - Long-presses `pnlDivider_shares` (`500ms`), drags right `+300dp` → asserts width clamps at `maxWidthDp` (`140dp`).
6. **`horizontalScrollKeepsSymbolFrozenAndRowsAligned`**:
   - At Fold cover (`345×840`): records `symbolLeft = pnlHeader_symbol.boundsInRoot.left`.
   - Swipes horizontally left on `pnlScrollRow_VOO` (`85% → 15%` width, `150ms`) until `pnlHeader_open_pct` is displayed.
   - Asserts `pnlHeader_symbol.boundsInRoot.left == symbolLeft` and `pnlCell_VOO_symbol.boundsInRoot.left == symbolLeft` (frozen!).
   - Asserts `pnlCell_VOO_open_pct.boundsInRoot.left == pnlHeader_open_pct.boundsInRoot.left` (pixel-locked alignment!).
7. **`idleRedrawZeroFramesOnPnlPage` (`IdleRedrawTest.kt`)**:
   - Extends/confirms existing `measure("pnl")` passes with **`frames == 0`** over `8,000 ms` after opening the updated P&L table (and after tapping a header to sort and scrolling horizontally).

---

## 11. Screenshot Verification Shot List & Conformance Checklist

### 11.1 Required Device Screenshots (`@CaptureOnly`)

| # | Shot Filename | Viewport | Locale | State Captured |
|---:|---|---|---|---|
| 1 | `pnl-r8f-default-cover-zh.png` | Fold cover (`345×840`) | `zh-CN` | Default 11-col table, `持仓市值 ▾`, summary tiles `当日盈亏 \| YTD盈亏 \| 开仓盈亏`, no top-right `排序` button, `编辑` button visible |
| 2 | `pnl-r8f-default-cover-en.png` | Fold cover (`345×840`) | `en` | Default 11-col table, `Mkt Value ▾`, summary tiles `Today P&L \| YTD P&L \| Since open`, no top-right `Sort` button, `Edit` button visible |
| 3 | `pnl-r8f-default-inner-zh.png` | Fold inner (`1100×840`) | `zh-CN` | Two-pane P&L, default 11-col table showing 8 full cols (`代码`..`YTD盈亏`) + peek of `YTD%`, `持仓市值 ▾`, summary tiles aligned, no `排序` |
| 4 | `pnl-r8f-default-inner-en.png` | Fold inner (`1100×840`) | `en` | Two-pane P&L, default 11-col table showing 8 full cols (`Symbol`..`YTD P&L`) + peek of `YTD %`, `Mkt Value ▾`, summary tiles aligned, no `Sort` |
| 5 | `pnl-r8f-edit-sheet-zh.png` | Phone/Cover (`345×840` or `393×852`) | `zh-CN` | Column Edit Sheet open: gray locked `代码`, final labels (`YTD盈亏`, `YTD%`, `开仓盈亏`, `开仓%`), checkboxes, `↑`/`↓` arrows, `恢复默认` |
| 6 | `pnl-r8f-edit-sheet-en.png` | Phone/Cover (`345×840` or `393×852`) | `en` | Column Edit Sheet open in English (`YTD P&L`, `YTD %`, `Since open`, `Since open %`) |
| 7 | `pnl-r8f-reordered-zh.png` | Fold inner (`1100×840`) | `zh-CN` | Table after moving `当日%` and `持仓市值` left beside frozen `代码` |
| 8 | `pnl-r8f-resized-zh.png` | Fold inner (`1100×840`) | `zh-CN` | Table after widening `持仓市值` (and narrowing `持股数量`) |
| 9 | `pnl-r8f-scrolled-frozen-zh.png` | Fold cover (`345×840`) | `zh-CN` | Horizontally scrolled right: `代码` frozen on left with shadow; `当日盈亏 \| 当日% \| YTD盈亏 \| YTD%` or `开仓盈亏 \| 开仓%` visible |
| 10 | `pnl-r8f-sorted-indicator-zh.png` | Fold cover (`345×840`) | `zh-CN` | Header-tapped sort active (e.g., `当日% ▾`, `YTD盈亏 ▾`, or `代码 ▴`) with clear `▴`/`▾` indicator and rows sorted accordingly |

### 11.2 Conformance Checklist

1. All 11 columns present in default order with final labels: `代码 | 持股数量 | 均价 | 价格 | 持仓市值 | 当日盈亏 | 当日% | YTD盈亏 | YTD% | 开仓盈亏 | 开仓%` (`en`: `Symbol | Shares | Avg Cost | Price | Mkt Value | Today P&L | Today % | YTD P&L | YTD % | Since open | Since open %`). Each label is stored in ONE `pnl_col_*` string resource reused across table headers, sort indicators, Column Edit Sheet, TalkBack, and summary `GainTiles` (`当日盈亏` / `YTD盈亏` / `开仓盈亏`; `Today P&L` / `YTD P&L` / `Since open`).
2. Shares and average cost are no longer shown under the ticker; each P&L `%` has its own column separate from `$` P&L.
3. Top-right `排序` / `Sort` button and menu are completely removed; sorting happens solely by tapping column headers.
4. Tapping an inactive header sorts ascending (`▴`); tapping the active header toggles ascending (`▴`) ↔ descending (`▾`); sort indicator never clips or ellipsizes.
5. `Edit` / `编辑` button opens the Column Edit Sheet with visibility checkboxes, `↑` (left) / `↓` (right) reorder controls, locked gray `代码` pinned at top, and `Reset to Default` / `恢复默认`.
6. Long-pressing a movable header drags to reorder; long-pressing a column right-edge divider resizes within `[min, max]`; quick tapping sorts; moving before `400ms` scrolls horizontally/vertically without conflict.
7. `代码` / `Symbol` stays frozen on the left during horizontal scroll with a scroll shadow when `scrollX > 0`, can never be moved or hidden, and is rendered gray in header and sheet.
8. Oversized numbers auto-shrink down to `9.5sp`, then compact (`K`/`M`/`B` or `万`/`亿`), then ellipsize safely with full values in TalkBack.
9. Visibility, order, widths, and sort persist in DataStore (`pnlTable.v1`) with full normalization and corruption/unknown-ID resilience.
10. `Edit Positions` (`edit = true`) is untouched; P&L idles at `0 fps` in `IdleRedrawTest`.
