# Round 8f Design Summary — P&L Holdings Table (`持仓明细`) Columns, Editor, Gestures & Persistence

- **Full Spec:** `/home/zyin/dev/market_viewer/docs/design/round8f-pnl-columns.md`
- **HTML & `@2x` PNG Mockups (`/home/zyin/dev/market_viewer/docs/design/mockups/`):**
  - Fold cover defaults (`345×840` dark): `round8f-pnl-cover-zh-dark.html`, `round8f-pnl-cover-en-dark.html` (`png/*.png`)
  - Fold inner two-pane defaults (`1100×840` dark): `round8f-pnl-inner-zh-dark.html`, `round8f-pnl-inner-en-dark.html` (`png/*.png`)
  - Column Edit Sheet (`393×852` dark): `round8f-pnl-edit-sheet-zh-dark.html` (`png/*.png`)
  - Horizontally scrolled + frozen `代码` + active sort (`345×840` dark): `round8f-pnl-scrolled-frozen-zh-dark.html` (`png/*.png`)

## Key Design Decisions

1. **11 Split Columns & Unified Table Across All Window Widths (§1–§2):**
   - Splits share count and average cost out from under the ticker, and splits each P&L `%` into its own column separate from `$` P&L.
   - Canonical default order & IDs (`910 dp` total default width):
     `symbol` (`代码` / `Symbol`, locked, `76dp` `[64..132]`) | `shares` (`持股数量` / `Shares`, `72dp` `[52..140]`) | `avg_cost` (`均价` / `Avg Cost`, `80dp` `[60..148]`) | `price` (`价格` / `Price`, `78dp` `[60..148]`) | `market_value` (`持仓市值` / `Mkt Value`, `96dp` `[72..180]`) | `today_pnl` (`当日盈亏` / `Today P&L`, `92dp` `[68..180]`) | `today_pct` (`当日%` / `Today %`, `72dp` `[56..132]`) | `ytd_pnl` (`年初至今盈亏` / `YTD P&L`, `96dp` `[72..180]`) | `ytd_pct` (`年初至今%` / `YTD %`, `76dp` `[56..132]`) | `open_pnl` (`开仓以来盈亏` / `Open P&L`, `96dp` `[72..180]`) | `open_pct` (`开仓以来%` / `Open %`, `76dp` `[56..132]`).
   - Replaces the `< 600dp` card layout with the **same frozen-column horizontally scrollable table at all widths** (Fold cover, phone, inner portrait, inner landscape) so header tap-to-sort and frozen scroll work identically everywhere once top-right `排序` is removed. Keeps existing P&L visual tokens (`56dp` min row height, `44dp` sticky header, `tnum`, semantic colors, `Edit Positions` `edit = true` untouched).
   - Frozen `代码` / `Symbol` uses a gray locked header tint (`#141416` dark / `#F2F2F7` light) + gray label (`color.text.tertiary`), opaque row background with crisp `16sp` Bold tickers, and a `1dp` divider + `6dp` right-edge fade shadow whenever `hScroll.value > 0`.

2. **Edit Columns Button & Modal Bottom Sheet (§3):**
   - Places **`Edit` / `编辑`** (`testTag("pnlEditColumns")`) on the right of the `HOLDINGS` / `持仓明细` section header (avoids collision with two-pane `×` and stays cleanly scoped to the table).
   - Opens a Material 3 `ModalBottomSheet` (`sheetMaxWidth = 540dp`) listing all 11 columns: `代码` / `Symbol` pinned at row 0 (gray, disabled checked checkbox, `已固定` / `Locked` badge, padlock icon); rows `1..10` have visibility checkboxes + `↑` (further left; disabled at index 1) and `↓` (further right; disabled at index 10) controls + `Reset to Default` / `恢复默认` footer. Every tap saves immediately.

3. **Direct-Manipulation Gesture Disambiguation (§4):**
   - **Spatial split + `400ms` (`longPressTimeoutMillis.coerceIn(300L, 500L)`) / `touchSlop` (`8dp`) gate** with stable `pointerInput(Unit)` keys and `rememberUpdatedState` (matches Round 8e `DayChart.kt` pattern):
     - Move `>= touchSlop` before `400ms` → vertical `LazyColumn` scroll or horizontal table scroll (`hScroll`).
     - Quick tap (`< 400ms`, `< touchSlop`) anywhere on header (including divider hit zone) → **Tap to sort**.
     - Long-press (`400ms`) movable header interior → **Drag reorder** (floating ghost chip, `2.5dp` accent insertion bar, edge auto-scroll, `LongPress` + `TextHandleMove` haptics, locks `hScroll` with `finally` cleanup, single DataStore write on drop). Long-press locked `代码` interior → no pickup, subtle `±3dp` nudge + TalkBack announcement.
     - Long-press (`400ms`) column right-edge divider (`±10dp` hit zone, including frozen `symbol` right edge capped at `min(132dp, 40% viewport)`) → **Drag resize** (`2.5dp` full-height accent guide + live `dp` pill, clamps to `[minWidthDp, maxWidthDp]` with boundary tick, single DataStore write on release).
   - Full TalkBack `customActions` parity on headers (`Move left/right`, `Hide`, `Widen/Narrow ±16dp`; `Widen/Narrow` only on locked `symbol`).

4. **Header Tap-to-Sort & Removal of Top-Right `排序` Button (§5):**
   - Completely removes the top-right `排序` / `Sort` button and `DropdownMenu` (`PortfolioScreen.kt:57–91`) and its ephemeral `rememberSaveable` state.
   - Tapping an inactive header sorts **ascending (`▴`)**; tapping the active header toggles **`▴` ↔ `▾`**; auto-saves to DataStore. Non-shrinking arrow layout prevents clipping at `minWidthDp`.
   - Nulls always sort last (asc & desc); deterministic tie-breaker is `symbol` ascending.
   - Fresh/upgrade default preserves v0.1.9's **`market_value` descending (`持仓市值 ▾`)** (no legacy DataStore key existed to migrate); hiding the active sort column falls back to `market_value` desc (or `symbol` asc if `market_value` is hidden).

5. **3-Tier Numeric Auto-Shrink & Compaction Ladder (§6):**
   - Synchronous `TextMeasurer` ladder inside `BoxWithConstraints` (zero relayout loops, zero idle frames):
     1. **Tier 1:** Step font size down from `baseSp` (`13.5sp` / `13.0sp`) to **`9.5sp`** in `0.5sp` increments keeping full exact digits.
     2. **Tier 2:** If still overflowing at `9.5sp`, apply locale-aware compaction (`K`/`M`/`B` in `en`, `万`/`亿` in `zh-CN`, fractional share decimal trim, or integer price/percent rounding) and re-measure from `baseSp` down to `9.5sp`.
     3. **Tier 3:** Hard backstop `9.5sp` + `TextOverflow.Ellipsis` + `clipToBounds()`, with full uncompacted exact values preserved in TalkBack semantics.

6. **DataStore Persistence (`pnlTable.v1`) & `0 fps` Idle Invariant (§7–§8):**
   - Persists `PnlTablePrefs(version, order, hidden, widthsDp, sortColumn, sortAscending)` under `stringPreferencesKey("pnlTable.v1")` via `MarketStore.updatePnlTable`.
   - `normalized()` runs on every read/write: corrupt JSON falls back cleanly, unknown IDs stripped, duplicates removed, missing columns appended in default order (forward-compatible), `symbol` forced to index `0` and never hidden, widths clamped & stored sparsely, hidden sort column falls back cleanly.
   - Single shared `ScrollState` across sticky header + all rows guarantees pixel-locked horizontal scroll with **0 idle frames** in `IdleRedrawTest`.

7. **Tests & Shot List (§10–§11):**
   - **Unit (`PnlTableTest.kt`):** default schema, full normalization/corruption/unknown-ID/locked-symbol resilience, hidden-sort fallback, all 11-column asc/desc comparators + nulls-last + symbol tie-break, DataStore round-trip, compaction formatting.
   - **Instrumented (`PnlTableDeviceTest.kt` + `IdleRedrawTest.kt`):** Fold cover (`345×840`) & inner (`1100×840`) in `zh` & `en`; absence of top-right `排序`/`Sort`; Edit Sheet (checkboxes, locked gray `代码`, `↑`/`↓` reorder, Reset, persistence); header tap-to-sort + persistence; drag-reorder (movable succeeds, locked `代码` rejected); drag-resize + min/max clamping; frozen-column horizontal scroll alignment; **`0` idle frames** on P&L.
   - **10 required device verification shots** defined in §11.1.


---

## Final P&L Label Fix-Up & Layout Consistency Note

- **Final UI labels applied across `docs/design/round8f-pnl-columns.md` and all 6 `round8f-*.html` / `@2x` PNG mockups:**
  - `zh-CN`: `YTD盈亏` / `YTD%`, `开仓盈亏` / `开仓%` (plus `当日盈亏` / `当日%`).
  - `en`: `YTD P&L` / `YTD %`, `Since open` / `Since open %` (plus `Today P&L` / `Today %`).
- **Summary `GainTiles` & single-string-resource rule (§1.1, §2.2, §9.1):** Explicitly adopted **YES** — summary tiles now reuse the exact same single `pnl_col_*` resources as table headers, sort indicators, Column Edit Sheet, and TalkBack (`pnl_col_today_pnl`, `pnl_col_ytd_pnl`, `pnl_col_open_pnl`; legacy `pnl_today`, `pnl_ytd`, `pnl_since_open`, `pnl_since_open_short`, `pnl_price` superseded; all `_full` duplicates removed; `PortfolioScreen.kt:228` shimmer check updated to `R.string.pnl_col_ytd_pnl`). Non-label conceptual prose (`pnl_basis_caption`, `pnl_footnote`, `pnl_ytd_excludes`, `pnl_empty_body`) stays untouched.
- **"Unified Table Everywhere" vs. "keep the current table layout" (§0, §2.5):** Documented explicitly — preserves v0.1.9's table visual grammar (`56dp` rows, sticky header, hairline dividers, responsive summary split) while intentionally replacing v0.1.9's `< 600dp` headerless stacked holding cards (`PortfolioScreen.kt:76, 179`) with the same horizontally scrollable frozen-`代码` table so header tap-to-sort (after removing top-right `排序`) and 11 customizable columns work uniformly on Fold cover (`345dp`), phone (`393dp`), and two-pane portrait (`515dp`).
- **Grep verification:** `0` remaining occurrences of `年初至今盈亏`, `开仓以来盈亏`, `年初至今%`, `开仓以来%`, `Open P&L`, or `Open %` in `docs/design/round8f-pnl-columns.md` and all 6 `round8f-*.html` mockups.
