# Round 8g design summary (v0.1.9 / versionCode 10, base f497711)

Design only. No app source or tests were changed. Nothing was committed or pushed. All docs are in `/home/zyin/dev/market_viewer/docs/design/` and cross-link each other.

| Doc | Topic | Status |
|---|---|---|
| `round8g-pnl-open-date.md` | P&L 开仓日期 column, 48 dp single-line rows, pnlTable v1→v2 migration | Done earlier. **Updated** with cross-links: 开仓日期 = earliest lot date; header third tap restores the default |
| `round8g-lots-edit-table.md` | (A) Lots data model + migration + P&L math + 4-column 编辑持仓 table | **New** |
| `round8g-edit-table-entry-reorder-delete.md` | (B) Entry row after magnifier pick, drag handle, delete/Undo, order persistence | **New** |
| `round8g-2x2-fonts-spacing.md` | (C) 2×2 widget: bigger fonts from the gap, tighter in-row spacing, 4–5 rows | **New** |
| `round8g-chart-sort-fixes.md` | (D) Fold 8 fixes: crosshair vs last-price tag, P&L sort reset, post-swipe offset, 2×2 scroll note | **New** |

## A. Lots + edit table
- **Model:** `Lot(id, symbol, shares, unitCost, date, totalCost, history, dismissed, checkedDate)`, stored as `LotBook(version=2, lots: List<Lot>)` under the **new key `positions.v2`**. List order = the user's global row order. `positions.v1` is never modified, so a downgrade is safe.
- **Migration:** each v1 Position becomes exactly one lot with id `v1-<SYM>`. Every field is copied (shares, avgCost→unitCost, totalCost, history, dismissed, checkedDate). A blank or invalid date becomes today (US/Eastern). Order = watchlist order, then unwatched symbols A→Z (what 编辑持仓 showed before).
  - Runs eagerly at app start, with a read-time fallback.
  - Idempotent and never throws.
  - Corrupt v2 is backed up to `positions.v2.corrupt` before it is overwritten.
  - A future version is read and then rewritten as v2.
- **Readers:** `MarketState.positions` stays, as a *derived merged* map (Σshares, ΣtotalCost, weighted avg, earliest date). The watchlist row, P&L columns, totals, and snapshot pruning are unchanged. A `position(symbol){}` compatibility shim keeps the existing tests working.
- **P&L math:**
  - 均价 = ΣtotalCost/Σshares (split-safe).
  - 开仓日期 = min lot date.
  - Splits are adjusted per lot (only events after that lot's date). `checkSplits` makes one fetch per symbol from the earliest due lot.
  - **YTD is exact per lot:** pre-Jan-1 lots use the prior-year close, this-year lots use their cost. YTD is null, never partial, if the close is missing.
  - Today P&L = Σ per-lot values. Same-day lots use their cost as the basis.
  - Fixture: NVDA 3 lots across the 2024-06-10 10:1 split → 160 sh, avg $123.88, opened 2024/06/03.
- **Table:**
  - Columns `代码 | 成本价 | 数量 | 持仓日期` (en `Symbol | Cost | Shares | Acquired`), plus a handle and a delete button on each row, plus an empty entry row whose 代码 cell is a magnifier (search opens in pick mode as an in-page overlay).
  - Inline decimal cells (accept `,` or `.`, shares > 0 with ≤ 6 dp, cost ≥ 0 because 0 is needed for gifts/RSUs), and an M3 DatePicker (≤ today; Input mode on short landscape screens).
  - **Auto-save per cell.** Invalid text is never persisted.
  - Width classes: compact < 480 dp and regular ≥ 480 dp.
  - Full TalkBack labels and actions.
  - `PositionEditor` is retired. The stock-detail Edit opens the table filtered to one symbol.

## B. Entry row, reorder, delete
- A pick converts the entry row **immediately** into a *draft* row, and a new empty entry row appears below it. Focus goes to 成本价.
- Drafts are UI-only (`rememberSaveable`). They are persisted only when cost and shares are valid (date defaults to today) and are then appended to the end.
- Duplicate tickers are allowed. Leaving with drafts asks "discard?".
- **⋮⋮ handle** (immediate drag from the handle only, ported from EditWatchlist) and **🗑 delete** on every row. The entry row has neither. A draft's handle is disabled.
- Order is **global** across tickers and saved automatically (list order, no index field). It does not affect P&L sort or numbers.
- **Delete uses an Undo snackbar (10 s), not a dialog.** It is reversible, matches watchlist removal, and is accessible. Deleting the last lot of a ticker cleans the year-end close and cache. Undo restores the same id at the same index.

## C. 2×2 widget
- **Root cause:** the symbol column absorbs all slack (`weight=1`), and the ladder's largest 2×2 style was 1.16×. The **real Fold 8 cells (257×217 inner, 272×234 cover) are wider than anything we simulated before**, which left a 46–50 dp gap.
- **Fix:** a continuous grow ladder (scale 1.36→1.00 in 0.02 steps) limited by measured width **and** by row height (≥ 2 dp inner padding). Session change % is kept when it costs ≤ 2 sp. The sparkline absorbs the residual (≤ 40×21).
- Simulated result: Fold inner 12.5→**15.5 sp** symbol, gap 46→**4.8 dp**. Fold cover 13→**17 sp**, gap 50→**5.1 dp**. 196×156 and 220×360 also grow. Reference, cover, and 168/132-wide cells are unchanged. No window shrinks.
- **Row counts unchanged:** 4 on 132×140 and 196×156, 5 everywhere else. Vertical tightening happens inside rows.
- Must-keeps (no footer, session icon, session column right-aligned before the sparkline, sparkline, cents, whole rows) are untouched by construction.

## D. Fold 8 fixes
- **2×2 scroll:** this is by design. The adapter holds the whole watchlist, and page 1 fits the viewport to the pixel (math in the doc). A regression test is added.
- **Crosshair:** in `f497711` the gutter has the reference/close tag and the `Now` label, and the crosshair is a vertical line only. Decision: **hide** the last-price tag and `Now` while scrubbing, and draw an inverted crosshair price chip and horizontal line.
  - Hide rather than offset, because an offset tag misstates its price, the gutter is too narrow, and nothing is lost.
  - The tag moves out of the cached backdrop Picture.
  - A testable `GutterTagsKey` semantics property is added.
  - **The implementer must reproduce on device first and note which elements overlapped.**
- **Sort reset:** the cycle is inactive → ▴ → ▾ → **default (持仓市值 ▾)**, and the result is saved. 持仓市值 itself toggles ▾/▴. If 持仓市值 is hidden, the default is 代码 ▴. TalkBack click labels announce the next action.
- **Post-swipe offset (cover):** pages have unequal heights (today's 2-line readout vs the historical 1-line "vs close" row, centered by the pager). Fixes:
  - A fixed readout slot and `verticalAlignment=Top`.
  - `pageSpacing=16.dp`.
  - A snap spring at StiffnessMedium, no bounce (the default MediumLow has a ~450 ms creeping tail).
  - Settled invariants and frame captures are specified.

## Tests and shots (all specified in the docs)
- Unit: LotsTest (U1–U21), LotTableStateTest (S1–S10), order/delete (O1–O4, D1–D5), WidgetFitTest (10), ChartGutterTest (4), PnlTableTest sort cycle (5).
- Instrumented: LotTableDeviceTest (11 + 7), widget gap/footer/icon/sparkline, crosshair hold, header third tap, pager settle.
- Shots: lots-r8g 1–35; widget-r8g before/after 1–62 including 257×217 and 272×234; chart-r8g crosshair 1–14 and swipe frames 1–9.

## Watch-outs for the implementer
- Doc C's font table comes from a desktop simulation (Roboto metrics, SemiBold approximated). Expect ±0.5 sp. The tests assert properties, not literal sizes, except for the Fold sizes, which have a range.
- `PositionFlowTest` must be rewritten for the table tags. Existing tests that call `store.position(...)` keep working through the shim.
- Keep `IdleRedrawTest` at 0 frames: P&L, 编辑持仓, detail after scrub.
