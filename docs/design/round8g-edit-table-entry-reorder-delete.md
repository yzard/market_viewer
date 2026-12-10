# Round 8g (B): Edit Table — Entry Row After a Magnifier Pick, Drag Handle, Delete Button

Delta spec on top of [round8g-lots-edit-table.md](round8g-lots-edit-table.md) (doc A) for app `info.zhuoyin.marketviewer` **v0.1.9 (versionCode 10, unchanged)**, base `f497711`. Request: Zhuo via 幕僚长, Dec 10 2026, 4:07 AM ET (addendum 2).

Other round 8g docs: [round8g-pnl-open-date.md](round8g-pnl-open-date.md) (P&L table), [round8g-chart-sort-fixes.md](round8g-chart-sort-fixes.md) (P&L sort third tap; chart fixes), [round8g-2x2-fonts-spacing.md](round8g-2x2-fonts-spacing.md) (widget).

**Precedence:** for the entry row after a pick, the per-row buttons, and lot order, this doc is normative. Doc A was written with these rules already applied (list order = persisted order, the entry row has no buttons, Undo snackbar), so the two docs do not conflict.

---

## 0. Decision Summary

| # | Question | Decision |
|---|---|---|
| 1 | When does the entry row convert? | **Immediately on symbol pick.** The picked row becomes a **draft lot row** (visually a normal row with the ticker in 代码), and a **new empty entry row** appears below it in the same frame. |
| 2 | Is an incomplete lot persisted? | **No.** A draft lives in UI state (`rememberSaveable`) until cost **and** shares are valid. Then it is written as a real `Lot` (date = picked date or today) and appended to the end of the global order. `Lot.shares > 0` is never violated in storage. |
| 3 | Defaults before typing | 成本价 empty, 数量 empty, 持仓日期 = `今日` / `Today` placeholder (stored as today at commit). **No prefill from the quote.** A prefilled market price would be silently wrong for most lots and would be persisted the moment shares were typed. |
| 4 | Where the empty entry row lives | UI only. It is never persisted and has no id. It is always the last item of the `LazyColumn`, and its 代码 cell always holds the magnifier. |
| 5 | Duplicate tickers | Allowed. Picking a symbol that already has lots creates another lot. |
| 6 | Focus after pick | Focus moves to the new draft's **成本价** and the IME opens (decimal). |
| 7 | Leaving with drafts | `AlertDialog` "放弃未完成的持仓？" / "Discard incomplete lot?" with [继续编辑 / Keep editing] [放弃 / Discard]. |
| 8 | Row buttons | Each lot row (committed or draft) has, on the right: **⋮⋮ drag handle**, then **🗑 delete**. The entry row has neither. |
| 9 | Drag start | **Immediate drag from the handle** (press and move, no long-press). Elsewhere on the row, a long-press does **not** start a drag, because the cells are text fields and long-press there means text selection. |
| 10 | Order scope | **Global** across all tickers (one flat user order). It is persisted as the order of `LotBook.lots`. The P&L page ignores it (it has its own sort). Merging is unaffected. |
| 11 | Delete confirmation | **Undo snackbar, no dialog.** |

---

## 1. Entry Row Behaviour After a Pick

### 1.1 UI State Model (Pure, Unit-Testable)

The table's row list is a pure function of persisted lots plus UI drafts. Put it in `LotTable.kt` as an `internal` model with no Compose types, so JVM tests can drive it:

```kotlin
@Serializable   // saved via a JSON-string Saver (no kotlin-parcelize plugin needed)
internal data class Draft(val key: String, val symbol: String, val cost: String = "", val shares: String = "",
                          val date: String? = null)                       // key = UUID; date null = today

internal sealed interface TableRow {
    data class LotRow(val lot: Lot) : TableRow
    data class DraftRow(val draft: Draft) : TableRow
    data object Entry : TableRow
}

internal data class EntryState(val cost: String = "", val shares: String = "", val date: String? = null)

internal data class LotTableState(val drafts: List<Draft> = emptyList(), val entry: EntryState = EntryState()) {
    /** Persisted lots in stored order, then drafts in creation order, then exactly one Entry. */
    fun rows(lots: List<Lot>): List<TableRow> = lots.map(TableRow::LotRow) + drafts.map(TableRow::DraftRow) + TableRow.Entry

    /** Magnifier pick: the entry row becomes a draft carrying anything already typed; a fresh entry row follows. */
    fun pick(symbol: String, key: String): LotTableState =
        copy(drafts = drafts + Draft(key, symbol, entry.cost, entry.shares, entry.date), entry = EntryState())

    fun edit(key: String, change: (Draft) -> Draft) = copy(drafts = drafts.map { if (it.key == key) change(it) else it })
    fun discard(key: String) = copy(drafts = drafts.filterNot { it.key == key })

    /** Returns the lot to persist (or null if not yet valid) and the state without that draft. */
    fun commit(key: String, today: (String) -> LocalDate, newId: () -> String): Pair<Lot?, LotTableState> {
        val d = drafts.firstOrNull { it.key == key } ?: return null to this
        val cost = parseDecimalInput(d.cost)?.takeIf(::validCost) ?: return null to this
        val shares = parseDecimalInput(d.shares)?.takeIf(::validShares) ?: return null to this
        val date = d.date ?: today(d.symbol).toString()
        return Lot(newId(), d.symbol, shares, cost, date, shares * cost) to discard(key)
    }
}
```

`EntryState` and `LotTableState` are also `@Serializable`. `LotTableState` is held in `rememberSaveable(saver = Saver(save = { Json.encodeToString(it) }, restore = { Json.decodeFromString(it) }))` in `LotTable`, so it survives rotation, fold/unfold, and the pick overlay. `parseDecimalInput`, `validCost`, and `validShares` are doc A §6.4.

### 1.2 Sequence

| Step | User action | State and visual result |
|---|---|---|
| 0 | Opens 编辑持仓 | `rows = lots… + Entry`. Entry: 🔍 · `成本价` · `数量` · `今日`. |
| 0b | *(optional)* Types `142.5` into the entry row's cost before picking | Kept in `entry.cost`. Nothing is persisted (no symbol). |
| 1 | Taps 🔍 → pick overlay → taps **AMD** | `pick("AMD", uuid)`: a draft row `AMD · 142.5 · (empty) · 今日` appears at the end. A **new empty entry row** appears below it. Both appear in one frame. Insert animation: `animateItem(fadeInSpec = tween(150), placementSpec = tween(180))`. |
| 2 | — | The draft's **成本价** field requests focus. The IME opens (`KeyboardType.Decimal`). If cost was prefilled in 0b, focus goes to **数量** instead (the first empty required field). The list scrolls so the draft row is in the top third (doc A §6.7). |
| 3 | Types shares `10`, IME Done (or focus leaves the draft) | `commit(key)` → valid → `store.addLot(lot)` (appended at the end of the global order) → the draft disappears from `drafts` and the same row now renders as a `LotRow` (same position, because lots come before drafts and this lot is last). No visual jump. |
| 3′ | Leaves cost or shares invalid | The draft stays, with the doc A error strip. Nothing is persisted. |
| 4 | Picks again (🔍 on the new entry row) | Another draft is appended below the first. There can be any number of drafts. |

**Commit timing:** a draft is committed on **every** IME action, focus loss, or date-picker confirm on that draft, as soon as `commit()` returns a lot. There is no explicit "add" button. This matches doc A's auto-save model.

**Multiple drafts completing out of order:** the display order is `lots + drafts`. If a later draft becomes valid first, it is appended to `lots` and moves above the earlier incomplete draft (one row up, animated by `animateItem`, 180 ms). This edge case is accepted. The alternative (persisting placeholders) breaks the "storage is always valid" rule.

### 1.3 Draft Row Appearance

| Part | Draft | Committed lot |
|---|---|---|
| 代码 | Ticker, `16sp` Bold `p.text` | Same |
| 成本价 / 数量 | Editable, placeholder `成本价`/`数量` while empty | Editable, always showing the stored value |
| 持仓日期 | `今日` in `p.tertiary` until picked; picked date in `p.secondary` | Date in `p.secondary` |
| ⋮⋮ handle | **Shown, disabled** (38 % alpha, not draggable, TalkBack "调整顺序（需先填写成本价和数量）" / "Reorder (enter cost and shares first)") | Enabled |
| 🗑 delete | **Enabled:** discards the draft at once. No Undo, because nothing was persisted and the typed text is all that is lost. A draft with no cost and no shares typed is the common "picked by mistake" case. | Enabled, with Undo (§2.3) |
| Left edge | 2 dp `p.accent` bar (`Spacer(Modifier.width(2.dp).fillMaxHeight())`) marking "not saved yet" | None |
| TalkBack | `"%1$s，未保存，需填写成本价和数量"` / `"%1$s, not saved, enter cost and shares"` | doc A `lot_row_a11y` |

### 1.4 Leaving With Drafts

- `BackHandler(enabled = state.drafts.isNotEmpty())`, the pane `×`, and `‹ 股票` all show `AlertDialog(title = lot_discard_title, text = lot_discard_body(n))` with **继续编辑 / Keep editing** (dismiss) and **放弃 / Discard** (confirm, `colorScheme.error`). Discard clears the drafts and closes the page.
- With no drafts, the page closes immediately. Everything committed is already saved.
- **Process death:** `rememberSaveable` restores drafts in the same task. After a cold start they are gone. That is acceptable because they were never data.

### 1.5 Focus Rules (Summary)

- After a pick: the first empty required field of the new draft (cost, otherwise shares).
- IME **Next** order inside a row: 成本价 → 数量 → the next row's 成本价 (lots, then drafts, then the entry row's 成本价).
- IME **Done** on a draft's 数量: commit attempt, then clear focus (IME hides).
- The magnifier is not part of the IME Next chain (it opens an overlay).
- After the pick overlay closes **without** a pick (Cancel/back): focus returns to `lotEntrySearch` (`FocusRequester`) so TalkBack users are not dropped at the top.

---

## 2. Row Buttons: Drag Handle and Delete

### 2.1 Geometry (Right Edge of Every Lot and Draft Row)

| | Compact `< 480dp` | Regular `≥ 480dp` |
|---|---|---|
| ⋮⋮ handle cell | 40 × 48 dp | 48 × 48 dp |
| 🗑 delete cell (right of the handle) | 40 × 48 dp | 48 × 48 dp |
| Handle glyph | 3 bars `18 × 2dp`, gap `3dp`, `p.secondary` (`p.text` while lifted). Same drawing as `EditWatchlist.kt:153-155`. | Same |
| Delete glyph | `Icons.Outlined.Delete`, 20 dp, `p.secondary`. **Not red at rest**, so the table does not read as an alarm wall. Pressed ripple: `colorScheme.error` at 12 %. | 22 dp |
| Entry row | Same two cells as **empty spacers** (keeps the columns aligned) | Same |

Handle-left / delete-right is the requested order. Delete on the far edge is the hardest of the two to hit by accident while scrolling with a right thumb past the handle.

### 2.2 Reorder

**Gesture.** Port the `EditWatchlist.kt:78-115` gesture with three changes:
1. The drag starts **only** when `down` lands inside a `lotHandle_<id>` bounds, and starts **immediately** (no `awaitLongPressOrCancellation`). Elsewhere, the pointer stream is left unconsumed, so text fields, taps, and the list's vertical scroll work normally.
2. Valid drop targets are **lot rows only**: indices `0 until lots.size` of the `LazyColumn`. Drafts and the entry row are never targets. Dragging below the last lot clamps to the last lot index.
3. Drafts cannot be lifted (disabled handle, §1.3).

Everything else is identical to the watchlist: the lifted row ghost (`shadow(8.dp)`, `p.elevated`, `RoundedCornerShape(12.dp)`), the original row at alpha 0, `HapticFeedbackType.LongPress` on lift and `TextHandleMove` per target change, edge auto-scroll (`56 dp` zones, `rowHeight/6` per frame), and `animateItem(placementSpec = tween(180))`.

**Persist.** On drop with `destination != from`: `store.moveLot(id, toIndex = destination)` (one `data.edit`: `lots.toMutableList().apply { add(toIndex.coerceIn(0, lastIndex), removeAt(from)) }`). There is no Save button. If the id disappeared mid-drag (deleted elsewhere), the move is a no-op.

**Scope: global order across tickers.**
- `LotBook.lots` is one flat list. A user can interleave symbols (for example NVDA L1, AAPL, NVDA L2) or group them however they like. Within-ticker ordering would force a two-level model (symbol order + lot order), a second persisted structure, and a second drag mode. A flat list is what a spreadsheet-like table implies.
- **Interaction with the P&L page:** none. The P&L table orders merged rows by `PnlTablePrefs.sortColumn` (default 持仓市值 ▾). `lots.merged()` sums values, so lot order never changes any number.
- **Interaction with other `positions` readers:** `MarketState.positions` (merged map) iterates symbols in first-appearance order of `lots`. Only `checkSplits()` iterates it, so the order has no visible effect.
- **Filtered view** (PositionCard sheet, doc A §6.8): handles are hidden. Subset reordering is not offered.

**Accessibility.**
- Handle `contentDescription`: `"调整 %1$s 第 %2$d 笔的顺序"` / `"Reorder %1$s lot %2$d"` (`lot_a11y_reorder`).
- Row `customActions` (as in `EditWatchlist.kt:121-128`): `a11y_move_up` (if index > 0), `a11y_move_to_top` (if index > 0), `a11y_move_down` (if index < lots.lastIndex), and `lot_a11y_delete`. Each calls `moveLot` / delete directly.
- After a move, announce `"已移至第 %1$d 行"` / `"Moved to row %1$d"` with `view.announceForAccessibility`.

### 2.3 Delete With Undo

**Flow.**
1. Tap 🗑 on a committed lot → `val removed = store.deleteLot(id)` (returns `index to lot`) → the row animates out (`animateItem` fade 150 ms).
2. Snackbar: `"已删除 %1$s 的一笔持仓"` / `"Deleted a %1$s lot"` (`lot_deleted_snack`), action **撤销 / Undo** (`action_undo`). Duration: `SnackbarDuration.Long` (10 s). It uses the page's own `SnackbarHost` (bottom, `imePadding()`, the `SearchScreen` snackbar styling at `Overlays.kt:306-309`).
3. Undo → `store.restoreLot(index, lot)`: re-insert at the **same index** with the **same id and all fields** (history, checkedDate, dismissed). If the id already exists (double tap), it is a no-op.
4. A second delete while a snackbar is showing dismisses the first snackbar (its Undo expires) and shows a new one. Only the most recent delete is undoable. This is the same rule as watchlist removal (`snack.currentSnackbarData?.dismiss()`).

**Why Undo and not a confirmation dialog.**
- The action is fully reversible: the exact `Lot` (including split history) is held in memory and restored by id at its index. Material guidance prefers Undo over confirmation for reversible destructive actions. A dialog on every row delete is friction in a table where users routinely prune several lots.
- It matches the app's existing pattern for the comparable action, watchlist removal (`MainActivity.kt:146`, `StockDetail.kt:197`, both Undo snackbars).
- The `f497711` `pos_remove_dialog_*` confirmation existed because removing a **position** wiped a whole symbol from a modal sheet. A lot row is a smaller unit and is visible in context.
- **Accessibility:** the Material 3 `Snackbar` is a polite live region, so TalkBack announces the message and the action. 10 s (`Long`) gives switch-access and TalkBack users time to reach Undo. The row's `lot_a11y_delete` custom action deletes and the snackbar is announced the same way. Undo is also reachable by the TalkBack "actions" menu while the snackbar is visible.

**Last lot of a ticker.** After deleting the last lot of a symbol, the symbol is no longer held. The doc A §4.1 side effects run (yearEnds entry and snapshot pruning, as `position(null)` did at `f497711`). The P&L row disappears, and the stock detail's `PositionCard` falls back to "+ 添加持仓". Undo restores the lot. The quote and year-end close are re-fetched by the normal paths, and P&L shows the LoadingBar for at most one poll.

**Deleting a draft** discards it at once with no snackbar (§1.3).

---

## 3. Order Persistence and Migration

- **Storage:** the order **is** `LotBook.lots` order in `positions.v2` (doc A §2.1). A reorder writes the whole list once. A new lot is appended. A delete removes in place. Undo re-inserts at the old index.
- **Why no `order`/`index` field:** the brief allows "index/order field". A list is the same information with no invariant to maintain. There are no duplicate or missing indices, no renumbering on delete, and no tie-break rule. If a future schema needs an explicit index, it can be derived from list position in a v3 migration.
- **Migration from v1:** doc A §3.2 sets the initial order to **watchlist order for held symbols, then unwatched held symbols A→Z**. That is the order 编辑持仓 displayed at `f497711` (`portfolioTickers()` = `tickers + positions.keys.minus(watched).sorted()`), so existing users see no reordering after the upgrade.
- **Restart behaviour:** order is read from DataStore on every `state` emission. A reorder survives process death, app update, and fold/unfold.
- **Corrupt or future data:** doc A §3.5. Duplicate ids are dropped keeping the first, so the order is still well-defined.

---

## 4. Strings (New)

| Key | en | zh-CN |
|---|---|---|
| `lot_a11y_reorder` | `Reorder %1$s lot %2$d` | `调整 %1$s 第 %2$d 笔的顺序` |
| `lot_a11y_reorder_draft` | `Reorder (enter cost and shares first)` | `调整顺序（需先填写成本价和数量）` |
| `lot_a11y_delete` | `Delete %1$s lot %2$d` | `删除 %1$s 第 %2$d 笔` |
| `lot_a11y_moved` | `Moved to row %1$d` | `已移至第 %1$d 行` |
| `lot_draft_a11y` | `%1$s, not saved, enter cost and shares` | `%1$s，未保存，需填写成本价和数量` |
| `lot_deleted_snack` | `Deleted a %1$s lot` | `已删除 %1$s 的一笔持仓` |
| `lot_discard_title` | `Discard incomplete lot?` | `放弃未完成的持仓？` |
| `lot_discard_body` | plurals: `%1$d row has no cost or shares yet and won't be saved.` / `%1$d rows have…` | `有 %1$d 行尚未填写成本价或数量，将不会保存。` |
| `lot_discard_keep` | `Keep editing` | `继续编辑` |
| `lot_discard_confirm` | `Discard` | `放弃` |

---

## 5. Tests

### 5.1 Unit — `tests/android/unit/LotTableStateTest.kt` (Pure JVM)

| # | Test | Assertions |
|---|---|---|
| S1 | `entryRowIsAlwaysLast` | For `lots ∈ {[], [a], [a,b]}` × `drafts ∈ {[], [d1], [d1,d2]}`: `rows(lots).last() == Entry`, and `rows.count { it is Entry } == 1`. |
| S2 | `pickConvertsEntryToDraftAndAppendsFreshEntry` | `s.pick("AMD","k1")` → `rows([a])` = `[LotRow a, DraftRow(AMD), Entry]`. The new `entry == EntryState()`. |
| S3 | `pickCarriesAlreadyTypedValues` | `entry = EntryState(cost="142.5")` → after pick, `draft.cost == "142.5"`, `entry.cost == ""`. |
| S4 | `repeatedPicksStackDraftsInOrder` | pick AMD, pick NVDA → drafts `[AMD, NVDA]`, Entry last. |
| S5 | `duplicateTickerAllowed` | lots contain NVDA; pick NVDA → `DraftRow(NVDA)` present. Commit creates a 2nd NVDA lot with a new id. |
| S6 | `commitRequiresValidCostAndShares` | Draft cost `""` → `(null, same)`. cost `"0"` shares `""` → null. cost `"0"` shares `"10"` → Lot(cost 0, shares 10). cost `"1,5"` shares `"2"` → 1.5. shares `"0"` → null. |
| S7 | `commitDefaultsDateToTodayPerSymbol` | `today = { if (it == "SHOP.TO") 2026-12-10 else 2026-12-09 }`. Draft without date → `lot.date == "2026-12-09"`. A picked date is kept. |
| S8 | `commitRemovesDraftAndKeepsEntryLast` | After commit, `drafts` lacks the key, and `rows(lots + lot)` ends with `[…, LotRow(lot), Entry]`. |
| S9 | `discardDraftHasNoSideEffect` | `discard(k)` → draft gone. No lot is produced. |
| S10 | `stateSurvivesSaver` | `saver.save(state)` → `restore` → equal (drafts and entry). |

### 5.2 Unit — Order and Delete (`LotsTest.kt`, Temp DataStore)

| # | Test | Assertions |
|---|---|---|
| O1 | `moveLotPersistsAcrossReopen` | lots `[A,B,C,D]`, `moveLot(D.id, 0)` → `[D,A,B,C]`. New `MarketStore` on the same file → same order. `moveLot(A.id, 99)` → clamps to last. Unknown id → no-op, raw string unchanged. |
| O2 | `moveAcrossTickersIsGlobal` | `[NVDA1, AAPL, NVDA2]`, `moveLot(NVDA2.id, 1)` → `[NVDA1, NVDA2, AAPL]`. `merged().keys == [NVDA, AAPL]`. Merged NVDA values are identical before and after the move. |
| O3 | `migrationOrderMatchesF497711EditOrder` | v1 + watchlist (doc A U14). Order equals `portfolioTickers()` order of the v1 state. |
| O4 | `appendAddsAtEnd` | `addLot(x)` → last. |
| D1 | `deleteOneOfSeveralLotsKeepsSymbolHeld` | 3 NVDA lots. `deleteLot(L2)` returns `(1, L2)`. 2 lots remain. `yearEnds["NVDA"]` is kept. Snapshot quote is kept. Merged shares `120`. |
| D2 | `deleteLastLotOfSymbolCleansSideData` | 1 AMD lot. Delete → no AMD in lots or `positions`. `yearEnds` has no AMD. Snapshot pruned (if AMD is not watched). |
| D3 | `undoRestoresSameIndexIdAndFields` | Delete L2 (with history and checkedDate) → `restoreLot(1, L2)` → the list equals the original exactly (data class equality). |
| D4 | `undoAfterOtherChangesClampsIndex` | Delete index 2 of 3, then delete index 0. Restore the first deletion at 2 → inserted at `min(2, size) = 1`. No crash. |
| D5 | `doubleUndoIsNoOp` | `restoreLot` twice → only one copy (id check). |

### 5.3 Instrumented — Add to `LotTableDeviceTest.kt` (345 and 1100 dp, zh and en)

1. `pickedSymbolBecomesRowWithNewEntryRowBelow`:
   - Tap `lotEntrySearch`, pick AMD.
   - A node `lotDraft_*` with text `AMD` exists. `lotEntryRow.top > lotDraft_*.bottom − 1`. `lotEntryRow` has the magnifier (`lotEntrySearch` displayed). Exactly one `lotEntryRow`.
   - The focused node is the draft's cost field (`SemanticsProperties.Focused`).
   - The store has **no** AMD lot yet.
   - Shot `entry-after-pick-{cover|inner}-{zh|en}`.
2. `draftCommitsOnlyWhenValid`: type cost `142.5` → still no AMD lot. Type shares `10`, Done → AMD lot persisted with `date == 2026-12-09`. The row's left accent bar is gone and the handle is enabled.
3. `rowButtonsPresentOnRowsAndAbsentOnEntry`:
   - Every `lotRow_<id>` has `lotHandle_<id>` and `lotDelete_<id>`, with handle.right ≤ delete.left + 1 and delete.right ≈ the row's right edge minus the inset (±1 dp).
   - Sizes: 40 × 48 dp (cover) or 48 × 48 dp (inner), ±1 px.
   - `lotEntryRow` has none.
   - Shot `row-buttons-{cover|inner}-{zh|en}`.
4. `dragHandleReordersAndPersists`:
   - Fixture NVDA1, NVDA2, NVDA3, AAPL, VOO. `performTouchInput { down(center of lotHandle_VOO); moveBy(0, −2.5 × rowHeight) in 10 steps; up() }`.
   - `until { lots.map(Lot::symbol) == [NVDA, NVDA, VOO, NVDA, AAPL] }` (VOO moved from index 4 to 2).
   - `scenario.recreate()` → same order.
   - P&L page row order is unchanged (still sorted by 持仓市值 ▾).
   - Shot `reordered-{cover|inner}-{zh|en}`.
5. `longPressOnCellDoesNotDrag`: long-press `lotCost_<id>` for 800 ms then move 100 dp → the order is unchanged, and text selection handles appear or the field is focused.
6. `deleteWithUndoMatrix`:
   - (a) Delete NVDA2 → snackbar `已删除 NVDA 的一笔持仓` shown. 2 NVDA rows. P&L merged shares `120`.
   - (b) Undo → 3 NVDA rows, NVDA2 at the original index.
   - (c) Delete AAPL (last lot) → P&L has no AAPL row. Undo → AAPL back.
   - (d) Delete a draft → no snackbar, the draft is gone.
   - TalkBack: the row custom action `lot_a11y_delete` deletes.
7. `leavingWithDraftAsksToDiscard`: pick AMD, press back → dialog shown. Keep editing → still on the page with the draft. Back → Discard → the page closes, and the store has no AMD lot.

### 5.4 Extra Shot List (Dark, `filesDir/round8g/`, prefix `lots-r8g-`)

| # | File | Width | Locale | State |
|---:|---|---|---|---|
| 21–24 | `entry-after-pick-{cover\|inner}-{zh\|en}.png` | 345 / 1100 | zh, en | Draft **AMD** row (accent bar, empty 成本价 focused with IME, `今日`), **new empty entry row below** with 🔍 |
| 25–28 | `row-buttons-{cover\|inner}-{zh\|en}.png` | 345 / 1100 | zh, en | Fixture §9.3 rows, each with ⋮⋮ and 🗑 on the right. Entry row without them. |
| 29–32 | `reordered-{cover\|inner}-{zh\|en}.png` | 345 / 1100 | zh, en | After moving VOO from row 5 to row 3 (global order across tickers) |
| 33–34 | `delete-undo-cover-{zh\|en}.png` | 345 | zh, en | Right after deleting NVDA L2: 2 NVDA rows + Undo snackbar |
| 35 | `reorder-lifted-cover-zh.png` | 345 | zh | Mid-drag: lifted ghost with shadow over the gap (capture inside the gesture before `up()`) |

---

## 6. Conformance Checklist

1. Picking a symbol with 🔍 turns the entry row into a row for that symbol at once, and a new empty entry row with 🔍 appears below it. The entry row is always last.
2. Nothing incomplete is ever stored. A row becomes a stored lot when its cost and shares are valid. The date defaults to today.
3. The same ticker can be picked again and becomes another lot.
4. Each row has ⋮⋮ (drag immediately to reorder) and 🗑 (delete with Undo) on the right. The entry row has neither.
5. Order is global, saved automatically, survives restarts, and does not affect the P&L page's sort or numbers.
6. Upgraded users see the same order 编辑持仓 showed before.
