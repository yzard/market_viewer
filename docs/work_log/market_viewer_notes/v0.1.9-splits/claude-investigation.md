# Round 8i — Stock splits / reverse splits: investigation of current code

Investigator: Claude Code (read-only). Base: local tip `52f9dfd` (round 8h), v0.1.9 (versionCode 10).
Paths below are relative to `src/android/app/src/main/java/info/zhuoyin/marketviewer/` unless noted otherwise.
Nothing in the repo or on any device was modified.

## TL;DR

- **The app already persists split adjustments per lot.** It does not adjust on the fly. `checkSplits()` fetches Yahoo split events, calls `Lot.adjust(...)`, and writes the new `shares`/`unitCost` plus an `AppliedSplit` history record back to DataStore. `totalCost` stays the same.
- **Bug against interpretation 1:** when a **new lot** is saved, the app immediately calls `checkSplits()`. This applies every split dated after the lot's 持仓日期 and up to today. So if the user types a past 持仓日期 and a split happened between that date and today, the typed qty/cost **get rescaled right after saving**. Changing an existing lot's 持仓日期 to an earlier date has the same effect.
- Interpretation 2 mostly **MATCHES** already. Forward and reverse splits are both handled, each lot separately, and the result is persisted. The rule that decides which splits apply is "split date > lot 持仓日期". It is not "split date > save time", because there is no save timestamp.

---

## A) 编辑持仓 save / load

### Data model (`Positions.kt:27-38`)
```kotlin
data class Lot(
    val id: String, val symbol: String, val shares: Double, val unitCost: Double,
    val date: String,                       // 持仓日期 (ISO yyyy-MM-dd)
    val totalCost: Double = shares * unitCost,
    val history: List<AppliedSplit> = emptyList(),   // applied-split log
    val dismissed: String? = null,                  // dismissed banner event id
    val checkedDate: String? = null,                // last trade date split-checked
)
```
There is **no `savedAt` / `createdAt` / `updatedAt`** field. The only dates are the user-entered `date` (持仓日期) and `checkedDate`. The old v0.1.6 spec in `docs/design/positions.md:25-28` listed `appliedSplitIds`/`updatedAt`, but the code never implemented them.

### The save itself stores the typed values
- Draft commit: `LotTable.kt:150-163`, `LotTableState.commit`
  ```kotlin
  return Lot(newId(), d.symbol, shares, cost, date, shares * cost) to discard(key)
  ```
- Fixed-symbol entry row: `LotTable.kt:348-360`, `Lot(UUID..., sym, shares, cost, date, shares * cost)`
- Inline edit of an existing lot's cost: `LotTable.kt:312-321`
  ```kotlin
  app.store.updateLot(lot.id) { it.copy(unitCost = v, totalCost = it.shares * v, checkedDate = null) }
  ```
  Shares: `LotTable.kt:324-333`, same pattern. On-dispose flush of pending edits: `LotTable.kt:226-246`, same pattern.
- Store write: `MarketStore.kt:73-91` (`addLot`, `updateLot`). Plain JSON write to DataStore key `positions.v2`, with no split math.

### …but a split check runs immediately after a new-lot save or a date change
- `LotTable.kt:340-344` (draft) and `LotTable.kt:362-365` (entry row):
  ```kotlin
  app.store.addLot(lot)
  app.scope.launch { app.checkSplits() }
  ```
- Changing 持仓日期 of an existing lot, `LotTable.kt:1051-1053`:
  ```kotlin
  app.store.updateLot(target.lot.id) { it.copy(date = iso, checkedDate = null) }
  app.scope.launch { app.checkSplits() }
  ```
- `checkSplits` (`MarketApplication.kt:223-246`) treats every lot with `date < tradeDate` and `checkedDate != tradeDate` as due. It fetches splits from the earliest lot date and calls `lot.adjust(events, date)`.
- `Lot.adjust` (`Positions.kt:159-178`) applies **every** event where `lot.date < event.date <= today` and whose id is not already in `history`:
  ```kotlin
  if (event.symbol != symbol || event.date <= date || event.date > today.toString() || ...
      result.history.any { it.event.id == event.id }) continue
  val ratio = event.numerator / event.denominator
  val shares = roundShares(result.shares * ratio)
  val cost = roundShares(result.unitCost / ratio)
  result = result.copy(shares = shares, unitCost = cost,
      history = result.history + AppliedSplit(event, result.shares, result.unitCost, shares, cost))
  ```
**Net effect:** say the user types 10 sh @ $1,184 with 持仓日期 2024-06-03 for NVDA. The 10:1 split on 2024-06-10 already happened before the save. Within seconds the lot is rewritten to 100 sh @ $118.40 with a history entry, and the "Adjusted for 10-for-1 split" banner appears. The code is designed this way. The old spec helper text says so (`docs/design/positions.md:70-71`: 「用于自动按该日期之后的拆股或合股调整数量与成本。」), and so does `docs/data-sources.md:100`. Unit test `LotsTest.kt:64-77` (`splitAdjustsOnlyLotsOlderThanTheSplit`) covers it.

Other details of the edit paths:
- **Inline cost/shares edits** only set `checkedDate = null` and do not call `checkSplits()` directly. The next foreground poll (`MarketApplication.kt:92`) re-checks the lot. It is not re-adjusted for splits already in its `history` (the id dedup at `Positions.kt:165`). So a typed value on an already-adjusted lot stays as typed. On a lot whose earlier check never ran (offline, or the first check failed), the typed value **is** later rescaled by all splits after the lot date.
- **Moving 持仓日期 earlier**, to before a split that is not yet in `history`, rescales the current (possibly just-typed) numbers.
- **Moving 持仓日期 later**, past a split already in `history`, does **not** undo the adjustment. History is kept and never removed.
- A lot dated **on** the split date is not adjusted (`event.date <= date` skips). A lot dated today is not checked at all (`it.date < date`, `MarketApplication.kt:233`).

### Load: raw stored values
`LotTable.kt:569-570`:
```kotlin
val costText = costEdits[lot.id] ?: formatLotCost(lot.unitCost)
val sharesText = sharesEdits[lot.id] ?: decimal(lot.shares)
```
The table shows the stored `unitCost`/`shares` with no on-the-fly conversion. After an auto-adjust, those stored values **are** the split-adjusted ones. A lot with `history` gets a split marker on its date cell, and long-pressing it opens the 拆股记录 dialog (`LotTable.kt:594-596, 644-646, 1079-1088`).

### Import / migration
- `migrateLots` (`Positions.kt:84-101`), v1 `positions.v1` → v2 `positions.v2`, copies `shares`, `avgCost`, `totalCost`, `history`, `dismissed`, `checkedDate` unchanged. It does no split math. Called from `MarketStore.kt:35-38` (lazy read) and `MarketStore.kt:48-54` (`migratePositions`).
- There is no other import path.

## B) Stored lots and later splits

- **Persisted, not on the fly.** `MarketApplication.kt:244`:
  ```kotlin
  for (lot in due) store.updateLot(lot.id) { current ->
      if (current != lot) current else lot.adjust(events, date).copy(checkedDate = date.toString())
  }
  ```
  This writes to DataStore through `MarketStore.updateLot`. If the user edited the lot during the fetch (`current != lot`), the update is skipped.
- **Total cost is unchanged.** `adjust` copies the lot without touching `totalCost` (`Positions.kt:171-175`). P&L uses `totalCost` (`Positions.kt:122, 140`).
- **Applied-splits marker / history.** Each lot has `history: List<AppliedSplit>` (`Positions.kt:17-19`: event + before/after shares and cost). Event id is `"$symbol:$date:$num:$den"` (`Positions.kt:12`). This id is the idempotency key. `checkedDate` records the last trade date on which the lot was checked. `dismissed` holds the event id whose banner the user dismissed (`MarketStore.kt:134-146`). There is no separate split table. The history lives inside each lot's JSON.
- **Reverse splits are handled.** The same code covers both, with ratio = numerator/denominator. For example 1:4 gives shares ×0.25 and cost ×4. Tests: `PositionsTest.kt:30-40`. UI strings: `pos_split_forward` / `pos_split_reverse` (`PositionCard.kt:89`, `res/values/strings.xml:228-229`). Shares are rounded to 6 dp (`Positions.kt:15`). Cost is rounded to 6 dp as well. The code does not handle fractional cash-in-lieu.
- **Per-lot vs merged.** Adjustment is per lot. `checkSplits` groups by symbol only to make one fetch per symbol (`MarketApplication.kt:231`), then adjusts each due lot against its own `date`. Merged views (`mergedPosition`, `Positions.kt:52-82`) sum the lots' shares and totalCost and combine histories by event id. They are computed on the fly from the already-adjusted lots and never written back. A legacy `Position.adjust` (`Positions.kt:180-195`) exists but has no production caller (grep shows only tests).
- **Source.** Yahoo Finance v8 chart, `Yahoo.kt:254-259`:
  ```
  https://query1.finance.yahoo.com/v8/finance/chart/{SYMBOL}?period1={earliest lot date 00:00 venue tz}&period2={now+1s}&interval=1d&events=split
  ```
  Parsed by `parseSplits` (`Positions.kt:197-209`). It reads `chart.result[0].events.splits.*.{date,numerator,denominator}` and converts the epoch to a local date in the venue zone. A symbol mismatch throws. No backend is involved, and split events are not cached locally (only the `splitAttempts` in-memory map, `MarketApplication.kt:51-55`).
- **Triggers.**
  1. Foreground poll start: `MarketApplication.kt:92` (`launch { checkSplits() }` inside `poll`). `poll` runs from `MainActivity.kt:172-175` while the Stocks or PnL page is visible and the activity is STARTED.
  2. After adding a lot: `LotTable.kt:343, 364`.
  3. After changing a lot date: `LotTable.kt:1053`.

  There is no WorkManager, widget-refresh or backend trigger (`WidgetRefresh.kt` and `StockWidget.kt` contain no split calls). Throttling: at most once per symbol per trade date per process for the same due set (`splitAttempts`). A lot that has been checked is skipped for the rest of that trade date.
- **Quirk.** If Yahoo returns no events, `checkedDate` is **not** stamped (`if (events.isEmpty()) continue`, `MarketApplication.kt:242`). Such lots are re-queried on each new process or trade date, and only the in-memory map dedups them. On IOException the lot stays untouched.
- **Lot date vs save time.** Only the lot date exists. A split is applied if `lotDate < splitDate <= today`, no matter whether the split was before or after the moment of saving.

## C) Price sources

- Live quote / mark: Yahoo v8 chart `quote()` (`Yahoo.kt:241-250`, with a Google Finance fallback) and `sessionQuotes`. These are current prices, so they are always in post-split units.
- Chart history (`ChartHistory.kt:70`) and the prior-day 1D pager use Yahoo `close`. Yahoo's `close` is retro-adjusted for splits (but not dividends; `adjclose` is not used). See `docs/data-sources.md:27`.
- Year-end close for YTD: `Yahoo.kt:229-233` → `parseYearEnd` (`Portfolio.kt:18-33`) uses split-adjusted `close`. It is cached with `fetchedOn` and treated as stale when any lot's `history` has a split with `event.date > fetchedOn` (`Portfolio.kt:8-12`, `PortfolioScreen.kt:53-55`).
- P&L (`returns`, `Positions.kt:118-157`; `holding`, `Portfolio.kt:45+`) compares the current/post-split price with the stored lot shares and totalCost. This is only consistent if the stored shares are in post-split units. If interpretation 1 stored a pre-split quantity for a lot dated before an already-happened split, then market value = price × shares would be off by the split ratio. Nothing else in the code would correct it.

## D) Comparison with the 幕僚长 interpretation

1. **"Save stores exactly what the user typed; never convert by splits after the lot's 持仓日期": DIFFERS.**
   The write itself stores the typed values. But new-lot saves (`LotTable.kt:343, 364`) and date changes (`LotTable.kt:1053`) immediately run `checkSplits()`. That function rescales the lot by every split with `持仓日期 < splitDate <= today`, including splits that happened before the save, and persists the result. Inline cost/shares edits on a lot already adjusted for those splits are kept as typed, because of the history-id dedup. On a lot not yet checked, they are rescaled at the next poll.
2. **"Already-saved lots auto-adjust for later splits/reverse splits, total cost unchanged, persisted, per lot": MATCHES in mechanism.**
   Forward and reverse splits, per lot, `totalCost` kept, history recorded, and a DataStore write are all already there (`MarketApplication.kt:223-246`, `Positions.kt:159-178`). Two differences:
   - The cutoff is the lot's 持仓日期, not the save time. There is no saved-at field to tell "split after save" from "split before save".
   - It only runs while the app is in the foreground (poll or edit). It never runs in the background or from the widget.

## E) Ambiguities in Zhuo's wording (stated as facts only, not decided)

- 「不要按当时买入时间之后的所有分拆股票算多少股票」: this most directly describes the current behaviour in D1 as unwanted. A split between 持仓日期 and the save moment is converted today, and Zhuo says not to. It does not say whether the user is expected to type post-split quantities, i.e. the current holding as the broker shows it today. If so, a cutoff based on the save time would need a new persisted timestamp such as `savedAt` / `enteredAt`, or a per-lot "splits up to X already reflected" marker. Today only `date`, `checkedDate` and `history` exist.
- 「如果已有的仓位那天经历了拆股」: 那天 can be read two ways:
  - (a) the day the split takes effect (ex-date), for a lot that already exists; or
  - (b) the lot's 持仓日期.

  The current code applies splits strictly after the 持仓日期 (`event.date <= date` skips). A lot dated **on** the ex-date is not adjusted.
- Splits between 持仓日期 and the save time (before saving): Zhuo's first sentence suggests they should not be applied. The current code applies them.
- Lots saved **before** a split, whose 持仓日期 is also before it: both interpretations and the current code agree that these should be adjusted.
- Lots saved **after** a split but dated **before** it (backfilled history): first sentence says don't convert. Current code converts.
- Existing data: lots already saved under the current rule may already contain auto-applied splits in `history`, including splits before their save time. The wording does not say whether those should be reverted. There is no saved-at timestamp to tell them apart afterwards. `checkedDate` is only the last check date, not the creation date.
- Editing an already-adjusted lot: "当时用户输入多少就是多少" presumably applies to edits too. Today edits keep `history`, so the same splits are not re-applied. This matches, unless the user moves the date earlier past a split that is not in `history`.
- Changing 持仓日期 later than an applied split does not undo it. The wording does not say what should happen in that case.
- Ex-date semantics: Yahoo's split `date` is the ex-date timestamp, converted to the venue zone. "Takes effect after the lot was saved" would need comparing an ex-date (a calendar day) with a save instant. For a save made on the ex-date itself, which side the split falls on is undefined in the wording.
- Price consistency: quotes and charts are post-split (C). Storing pre-split typed quantities without conversion would make market value / P&L wrong by the split ratio. The wording does not say whether that case is expected to arise. It would not arise if users always type current, post-split holdings.
