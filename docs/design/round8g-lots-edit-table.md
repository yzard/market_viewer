# Round 8g (A): Positions Become Lots, and 编辑持仓 Becomes a 4-Column Edit Table

Delta spec for app `info.zhuoyin.marketviewer` **v0.1.9 (versionCode 10, unchanged)**, base commit `f497711`. Request: Zhuo via 幕僚长, Dec 10 2026, 4:04 AM ET (addendum 1).

Related round 8g docs. Read them together:
- [round8g-pnl-open-date.md](round8g-pnl-open-date.md): P&L table `开仓日期` column, 48 dp rows, `pnlTable` v2. **Interaction:** a merged P&L row's `开仓日期` is the **earliest lot date** (§5.3 here).
- [round8g-edit-table-entry-reorder-delete.md](round8g-edit-table-entry-reorder-delete.md) (addendum 2): entry-row conversion after a magnifier pick, the drag handle and delete button on each row, and persisted global order. **That doc is normative for those three behaviours.** This doc defines the table, the data model, the migration, and the P&L math.
- [round8g-chart-sort-fixes.md](round8g-chart-sort-fixes.md) (addendum 4): P&L header third tap restores the default sort.
- [round8g-2x2-fonts-spacing.md](round8g-2x2-fonts-spacing.md) (addendum 3): widget only. No widget reads positions, so nothing there depends on this doc.

Design only. No source, test, or version change is made by this document.

---

## 0. Decision Summary

| # | Topic | Decision |
|---|---|---|
| 1 | Data model | `Position` (one per symbol) is replaced by **`Lot`** (many per symbol). Persisted as **`LotBook(version = 2, lots: List<Lot>)`** under a **new DataStore key `positions.v2`**. The **list order is the user's global row order** (addendum 2 §3). `positions.v1` is never modified or deleted in 0.1.9, so a downgrade still finds the old data. |
| 2 | Migration | Each v1 `Position` becomes **exactly one** `Lot` with the deterministic id `"v1-<SYMBOL>"`. Every field is copied: `shares`, `avgCost → unitCost`, `totalCost`, `entryDate → date`, `history`, `dismissed`, `checkedDate`. A blank or invalid `entryDate` becomes **today** (US/Eastern trade-date convention, §3.4). Order = watchlist order for held symbols, then unwatched held symbols A→Z (the order 编辑持仓 showed at `f497711`). The migration is eager at app start, idempotent, and never throws. |
| 3 | Readers | `MarketState.positions: Map<String, Position>` **stays**, but is now **derived** by merging each symbol's lots (`Σshares`, `ΣtotalCost`, weighted `avgCost`, earliest date). Every reader that only needs the aggregate (watchlist row, P&L table columns, totals, `portfolioTickers()`, snapshot pruning) keeps working unchanged. Readers that need lots (P&L math, split checking, year-end usability, the edit table, `PositionCard`) read the new `MarketState.lots`. |
| 4 | P&L merge | One P&L row per symbol. `均价 = ΣtotalCost / Σshares` over the lots, after split adjustment. `开仓日期 = min(lot.date)`. Splits are adjusted **per lot**: `event.date > lot.date`. Today, YTD, and since-open P&L are **sums of per-lot values** (§5). |
| 5 | Edit table | 编辑持仓 (`PortfolioScreen(edit = true)`) becomes one table with header **`代码 | 成本价 | 数量 | 持仓日期`** (en **`Symbol | Cost | Shares | Acquired`**), one row per lot, then **one empty entry row at the bottom**. The entry row's 代码 cell is a magnifier button that opens ticker search in pick mode. Cost and shares are typed inline. The date is a Material 3 `DatePickerDialog`. An empty date means **today**. |
| 6 | Saving | **Auto-save. There is no Save or Done button.** Each committed cell edit is written at once with `MarketStore.updateLot(id)`. A new row is persisted when its symbol, cost, and shares are all valid (addendum 2 §1). Invalid text is never persisted. It shows an inline error and is discarded if the user leaves. |
| 7 | Date | **Always mandatory.** It is never null and never blank in the v2 model. The UI never offers "no date". |
| 8 | Delete | The trash button on each row (addendum 2 §2) deletes that lot and shows an **Undo snackbar**. There is no confirmation dialog. |

---

## 1. Files the Implementer Touches

| File | Change |
|---|---|
| `Positions.kt` | Add `Lot`, `LotBook`, `migrateLots()`, `decodeLots()`, `List<Lot>.merged()`, `Lot.adjust()` (per lot), `Lot.asPosition()`. Keep `Position`/`PositionBook` (v1 decode + merged view). |
| `Portfolio.kt` | `holding()` takes `lots: List<Lot>`. Add per-lot `returns` aggregation, per-lot YTD, and `YearEndClose.usable(lots, …)`. |
| `MarketStore.kt` | `positions.v2` key, `lots` in `MarketState`, eager `migratePositions()`, `addLot`/`updateLot`/`deleteLot`/`restoreLot`/`moveLot`, compatibility `position(symbol) {}` shim, `saveYearEnd` guard on lots. |
| `Models.kt` | `MarketState.lots: List<Lot>`; `positions` becomes the merged map. |
| `MarketApplication.kt` | `checkSplits()` per lot (§4.3). Call `store.migratePositions(today)` once in `onCreate`. |
| `PortfolioScreen.kt` | `edit = true` branch is replaced by `LotTable(...)`. The unheld-watchlist "+ 添加" section is removed. The `edit = false` branch builds rows from lots. |
| **new** `LotTable.kt` | Table, header, lot row, entry row, cells, validation, date picker, symbol-pick overlay. |
| `PositionCard.kt` | Card shows the merged position plus lot count. "编辑" opens a sheet with `LotTable(symbol = ticker)`. `PositionEditor` is deleted (§6.8). |
| `Overlays.kt` | `SearchScreen` gets an optional `pick: ((Ticker) -> Unit)?` mode (§6.5). |
| `PnlTablePrefs.kt` | No change. `SHARES`/`AVG_COST`/`OPEN_DATE` read the merged `h.position`. |
| `res/values*/strings.xml` | Strings in §7. |
| Tests | §9. |

`StockList.kt`, `StockWidget.kt`, `WidgetRefresh.kt`, and `PnlColumnSheet.kt` need **no change**.

---

## 2. Data Model

### 2.1 `Lot` and `LotBook` (`Positions.kt`)

```kotlin
@Serializable
data class Lot(
    val id: String,                     // stable; "v1-<SYMBOL>" for migrated lots, UUID for new lots
    val symbol: String,                 // Ticker.symbol, uppercase, as stored in the watchlist
    val shares: Double,                 // current, split-adjusted, > 0
    val unitCost: Double,               // current per-share cost of THIS lot, split-adjusted, >= 0
    val date: String,                   // ISO yyyy-MM-dd, mandatory, <= trade date when written
    val totalCost: Double = shares * unitCost,   // invariant under splits (what was paid)
    val history: List<AppliedSplit> = emptyList(),
    val dismissed: String? = null,      // split banner dismissed for this event id
    val checkedDate: String? = null,    // last trade date splits were checked for this lot
)

@Serializable
data class LotBook(val version: Int = VERSION, val lots: List<Lot> = emptyList()) {
    companion object { const val VERSION = 2 }
}

internal fun Lot.asPosition() = Position(shares, unitCost, date, totalCost, history, dismissed, checkedDate)
```

- **`unitCost` vs `avgCost`:** in the edit table, `成本价` is the per-share cost **of that lot**. The P&L `均价` is the weighted average over lots. Different names prevent mixing them up.
- **`totalCost`** keeps the v1 meaning: the amount paid. Splits change `shares` and `unitCost` but not `totalCost`. This is why the weighted average uses `totalCost` (§5.1).
- **`id`** is used for `LazyColumn` keys, `updateLot`, delete/undo, and drag. New lots use `UUID.randomUUID().toString()`. Migrated lots use `"v1-" + symbol`, so a read-time derivation and the eager write produce identical books (idempotent, §3.3).
- **Order:** the persisted order **is the list order**. There is no separate `order`/`index` field. One list is the single source of truth: a reorder is one atomic list write, and nothing needs renumbering or can drift out of sync. Addendum 2 §3 defines reorder.

### 2.2 Merged View (Unchanged Readers)

```kotlin
/** One aggregate Position per symbol, in first-appearance order of `lots`. */
internal fun List<Lot>.merged(): Map<String, Position> =
    groupBy(Lot::symbol).mapValues { (_, group) -> group.mergedPosition() }   // groupBy keeps first-appearance order

internal fun List<Lot>.mergedPosition(): Position {
    val shares = sumOf(Lot::shares)
    val cost = sumOf(Lot::totalCost)
    val history = flatMap(Lot::history).groupBy { it.event.id }.map { (_, applied) ->
        val before = applied.sumOf(AppliedSplit::beforeShares)
        val after = applied.sumOf(AppliedSplit::afterShares)
        AppliedSplit(applied.first().event, before,
            if (before > 0) applied.sumOf { it.beforeShares * it.beforeCost } / before else 0.0,
            after, if (after > 0) applied.sumOf { it.afterShares * it.afterCost } / after else 0.0)
    }.sortedBy { it.event.date }
    val latest = history.lastOrNull()?.event?.id
    val dismissed = latest?.takeIf { id -> filter { l -> l.history.any { it.event.id == id } }.all { it.dismissed == id } }
    return Position(shares = shares, avgCost = if (shares > 0) cost / shares else 0.0,
        entryDate = minOf(Lot::date), totalCost = cost, history = history,
        dismissed = dismissed, checkedDate = mapNotNull(Lot::checkedDate).minOrNull())
}
```

- `MarketState.positions` (`Models.kt:59`) becomes `val positions: Map<String, Position> get() = lots.merged()`. Compute it once per state emission: make it a constructor value that `MarketStore.state` fills, not a getter re-evaluated per access.
- ISO dates compare correctly as strings, so `minOf(Lot::date)` is the earliest date. Lot dates are always valid ISO after migration.
- **Readers that keep using `positions` without change:** `StockList.kt:105` (watchlist row shares, value, gain), `MainActivity.kt:146,171,259,304`, `Models.kt:78 portfolioTickers()`, `MarketStore.forList(..., held)`, `PnlColumn.number()` (`SHARES`, `AVG_COST`), `totals()` (via `Holding.position`), `StockDetail(position = …)`.
- `StockList` row P&L (`value − totalCost`) is correct with merged values, because since-open P&L is additive (§5.2).

---

## 3. Persistence and Migration

### 3.1 Keys

| Key | Content | 0.1.9 + 8g behaviour |
|---|---|---|
| `positions.v1` | `PositionBook(version = 1, positions: Map<String, Position>)` | **Read only** (migration source). Never written, never deleted. |
| `positions.v2` | `LotBook(version = 2, lots)` | Read and written by every position mutation. |
| `positions.v2.corrupt` | Raw string | Written once, just before a corrupt `positions.v2` would be overwritten (§3.5). |
| `yearEndCloses.v1` | `Map<symbol, YearEndClose>` | Unchanged format. The usability rule changes (§5.4). |

### 3.2 Migration Function (Pure, Unit-Testable)

```kotlin
/** v1 -> v2. Never throws. `watchlist` gives row order. `today` replaces a missing or invalid date. */
internal fun migrateLots(v1: PositionBook, watchlist: List<String>, today: LocalDate): LotBook {
    val held = v1.positions.keys
    val order = watchlist.filter(held::contains) + (held - watchlist.toSet()).sorted()
    return LotBook(lots = order.map { symbol ->
        val p = v1.positions.getValue(symbol)
        Lot(id = "v1-$symbol", symbol = symbol, shares = p.shares, unitCost = p.avgCost,
            date = parseIsoDate(p.entryDate)?.toString() ?: today.toString(),
            totalCost = p.totalCost, history = p.history, dismissed = p.dismissed, checkedDate = p.checkedDate)
    })
}
```

`parseIsoDate` is the strict parser added in [round8g-pnl-open-date.md §3.2](round8g-pnl-open-date.md). `"2026-2-10"`, `""`, and `"garbage"` all count as missing.

**Field mapping. Nothing on `Position` is lost:**

| `Position` (v1) | `Lot` (v2) | Note |
|---|---|---|
| `shares` | `shares` | Copied as is (already split-adjusted) |
| `avgCost` | `unitCost` | Copied as is |
| `totalCost` | `totalCost` | Copied as is (not recomputed, so legacy rounding is kept) |
| `entryDate` | `date` | Valid ISO is copied. Blank or invalid becomes `today`. |
| `history` | `history` | Copied. Keeps `AppliedSplit` before/after values. |
| `dismissed` | `dismissed` | Copied |
| `checkedDate` | `checkedDate` | Copied. Splits are not re-fetched on the first run after the upgrade. |
| map key | `symbol`, `id = "v1-$symbol"` | |

Values are migrated **verbatim**, even out-of-range ones such as `shares = 0` written by a hand-edited file. The edit table shows such a cell in its error state (§6.4) so the user can fix it. Migration never drops a position.

### 3.3 When Migration Runs

```kotlin
// MarketStore
suspend fun migratePositions(today: LocalDate) = data.edit { prefs ->
    if (prefs[lotsKey] != null) return@edit                       // idempotent: v2 exists -> no-op
    val v1 = prefs.readOrNull<PositionBook>(positions) ?: return@edit   // nothing to migrate, write nothing
    prefs[lotsKey] = codec.encodeToString(migrateLots(v1, prefs.read(watchlist, defaults).map(Ticker::symbol), today))
}

private fun Preferences.lotBook(): LotBook =
    decodeLots(this[lotsKey])                                      // v2 present and valid
        ?: readOrNull<PositionBook>(positions)?.let { migrateLots(it, read(watchlist, defaults).map(Ticker::symbol), today()) }
        ?: LotBook()
```

- **Eager:** `MarketApplication.onCreate` launches `store.migratePositions(LocalDate.now(clock.withZone(eastern)))` on `app.scope` before the first `checkSplits()`. It runs in one `DataStore.edit`, so it is atomic.
- **Read-time fallback:** until that write lands (the first frame), `state` derives the same book. The ids are deterministic, so the UI sees identical lots before and after.
- `MarketStore` gets a `today: () -> LocalDate = { LocalDate.now(eastern) }` constructor parameter. Tests pass a fixed lambda.
- **Idempotent:** running `migratePositions` N times leaves exactly one v2 value. `migrateLots(v1, w, t)` is pure, so the same input gives the same output.
- **Fresh install:** no v1 and no v2 → `LotBook()` → nothing is written.

### 3.4 "Today" for a Missing Date

The migration has no per-symbol market, so it uses the app-wide fallback that `PositionCard.kt:46` already uses: `LocalDate.now(app.clock.withZone(eastern))`. In the UI (§6.3), "today" for a new lot is that symbol's venue trade date, `market?.tradeDate ?: venue.tradeDate(clock.instant())`, which is the same expression `PortfolioScreen.kt:194` passes to the editor today. The two agree for US symbols. For non-US symbols they can differ by one day around midnight. That is acceptable for a one-time backfill.

### 3.5 Corrupt and Forward-Compatible Data

```kotlin
internal fun decodeLots(raw: String?): LotBook? = raw?.let {
    try { codec.decodeFromString<LotBook>(it) } catch (_: IllegalArgumentException) { null }   // SerializationException included
}
```

| Stored `positions.v2` | Result |
|---|---|
| absent | Derive from v1 (or empty). |
| valid, `version == 2` | Use it. |
| valid, `version > 2` (future build, then downgrade) | Use it. Unknown keys are ignored (`ignoreUnknownKeys = true`). The next write records `version = 2` and drops unknown fields. This matches the 8f/8g `pnlTable` forward-compat rule. |
| corrupt (`{broken`, `[]`, wrong types) | **Never crash.** The UI shows the v1-derived book (or empty). Before the first mutation overwrites it, copy the raw string to `positions.v2.corrupt` **once**, if that key is absent. Data is never silently destroyed. |
| `lots` contains a lot with a duplicate `id` | Keep the first and drop later duplicates on decode (`distinctBy(Lot::id)`). This can only come from hand-edited data. |

---

## 4. Store API and Split Checking

### 4.1 Mutations (`MarketStore`)

All are single `data.edit {}` transactions on `positions.v2` that start from `prefs.lotBook()`:

```kotlin
suspend fun addLot(lot: Lot)                                        // append at end of global order
suspend fun updateLot(id: String, transform: (Lot) -> Lot)          // no-op if id is gone
suspend fun deleteLot(id: String): Pair<Int, Lot>?                  // returns (index, lot) for Undo
suspend fun restoreLot(index: Int, lot: Lot)                        // Undo: re-insert at coerceIn(0, size), skip if id exists
suspend fun moveLot(id: String, toIndex: Int)                       // addendum 2 §3
suspend fun dismissSplit(symbol: String, eventId: String)           // sets dismissed on every lot of symbol that contains the event
```

- **Side effects that `position(null)` had at `f497711` (`MarketStore.kt:51-54`)** apply when the **last lot of a symbol** is deleted: drop the symbol's `yearEnds` entry and prune the snapshot with `forList(watchlist, remainingSymbols)`. Undo restores the lot only. Its quote and year-end close are re-fetched by the normal poll and P&L paths.
- **Compatibility shim** (existing tests call it in 6 places, including `PnlTableDeviceTest`, `IdleRedrawTest`, `ReleaseCapture`, and `Round8DeviceTest`):
  ```kotlin
  /** Treats the symbol's lots as ONE position. Non-null replaces all of the symbol's lots with a single lot
   *  (keeping the first lot's id and index, or appending "v1-<SYMBOL>"). Null deletes all of them. */
  suspend fun position(symbol: String, transform: (Position?) -> Position?)
  ```
  The `Position` passed in is `mergedPosition()` (or `null`). A returned `Position` with a blank `entryDate` is stored with `today()`. Only tests and the migration-era code paths use the shim. The UI uses the lot API.

### 4.2 `saveYearEnd` Guard

`saveYearEnd(symbol, expected: Position, close)` becomes `saveYearEnd(symbol, expected: List<Lot>, close)`. It saves only if `prefs.lotBook().lots.filter { it.symbol == symbol } == expected`, the same race guard against an edit made mid-fetch. `PortfolioScreen.kt:43-56` passes `h.lots` where it passed `h.position`.

### 4.3 Per-Lot Split Adjustment (`Positions.kt:47` region and `MarketApplication.kt:53-72`)

`Position.adjust` becomes `Lot.adjust` with **identical** rules, keyed on the lot's own date:

```kotlin
internal fun Lot.adjust(events: List<SplitEvent>, today: LocalDate): Lot {
    var result = this
    for (event in events.sortedBy { it.date }) {
        if (event.symbol != symbol || event.date <= date || event.date > today.toString() ||   // ONLY splits after THIS lot's date
            !event.numerator.isFinite() || !event.denominator.isFinite() || event.numerator <= 0 ||
            event.denominator <= 0 || event.numerator == event.denominator ||
            result.history.any { it.event.id == event.id }) continue
        val ratio = event.numerator / event.denominator
        if (!(result.shares * ratio).isFinite() || !(result.unitCost / ratio).isFinite()) continue
        val shares = roundShares(result.shares * ratio)
        if (shares <= 0) continue
        val cost = roundShares(result.unitCost / ratio)
        result = result.copy(shares = shares, unitCost = cost,                      // totalCost unchanged
            history = result.history + AppliedSplit(event, result.shares, result.unitCost, shares, cost))
    }
    return result
}
```

- A lot dated **on** the split's effective date (`event.date == lot.date`) is **not** adjusted. It was bought at the post-split price. This is the existing rule.
- Two lots of the same symbol that straddle a split: only the older lot is adjusted, and each lot keeps its own `history` and `checkedDate`.

```kotlin
internal suspend fun checkSplits() = splitLock.withLock {
    val state = store.state.first()
    for ((symbol, group) in state.lots.groupBy(Lot::symbol)) {
        val ticker = state.tickers.find { it.symbol == symbol } ?: Ticker(symbol, "")
        val venue = resolveVenue(ticker, state.snapshot.quotes[symbol]?.venue ?: VenueInfo())
        val date = venue.tradeDate(clock.instant())
        val due = group.filter { it.date < date.toString() && it.checkedDate != date.toString() }
        if (due.isEmpty()) continue
        val attempt = date.toString() to due                         // splitAttempts: MutableMap<String, Pair<String, List<Lot>>>
        if (splitAttempts[symbol] == attempt) continue
        val events = try { yahoo.splits(symbol, LocalDate.parse(due.minOf(Lot::date)), venue.zone, clock) }   // one fetch from the earliest due lot
            catch (_: IOException) { splitAttempts[symbol] = attempt; continue }
        splitAttempts[symbol] = attempt
        if (events.isEmpty()) continue                                // f497711 parity: checkedDate is not stamped when there are no events
        for (lot in due) store.updateLot(lot.id) { current ->
            if (current != lot) current else lot.adjust(events, date).copy(checkedDate = date.toString())
        }
    }
}
```

**User edits after a split:** if the user edits `成本价`, `数量`, or `持仓日期` of a lot (§6.4), the typed values are taken as the lot's **current, post-split** state. `totalCost` becomes `shares × unitCost`, `history` is kept for display, and `checkedDate` is cleared so the next `checkSplits()` re-checks. Events already in `history` are never applied twice (`history.any { … }` guard). This is the same contract as `PositionEditor` at `f497711`.

---

## 5. P&L With Lots (`Portfolio.kt`)

`holding()` changes signature, and `Holding` gains `lots`:

```kotlin
internal data class Holding(val ticker: Ticker, val lots: List<Lot>, val position: Position /* = lots.mergedPosition() */,
    val currency: String, val mark: Returns, val today: Gain?, val ytd: Gain?, val open: Gain?,
    val date: LocalDate, val openedThisYear: Boolean)

internal fun holding(ticker: Ticker, lots: List<Lot>, quote: Quote?, market: MarketSchedule?, date: LocalDate, prior: YearEndClose?): Holding
```

`PortfolioScreen.kt:32-39` builds rows from `state.lots.groupBy(Lot::symbol)` in `portfolioTickers()` order (so `edit = false` row identity and keys, `h.ticker.symbol`, are unchanged).

Notation: lots `i = 1..n` of one symbol, `sᵢ = shares`, `cᵢ = totalCost`, `uᵢ = unitCost`, `dᵢ = date`, `m = mark` (same for all lots), `T = date` (venue trade date), `J = T.withDayOfYear(1)`.

### 5.1 Weighted Average Cost (均价)

```
Σs = Σᵢ sᵢ          Σc = Σᵢ cᵢ          均价 = Σc / Σs    (Σs > 0; else 0)
```

Because `cᵢ` is invariant under splits and `sᵢ` is split-adjusted, `均价` is automatically the post-split average. Example (fixture §9.3): `Σc = 11,500 + 4,720 + 3,600 = 19,820`, `Σs = 100 + 40 + 20 = 160`, `均价 = 123.875` → **`$123.88`**. Do **not** average `unitCost`: per-lot `unitCost` is rounded to 6 dp after splits, while `totalCost` is exact.

### 5.2 Market Value, Since-Open P&L

```
value     = m × Σs                                     (null if m == null)
open      = Gain(value − Σc, Σc)                        open% = (value − Σc) / Σc × 100   (Σc > 0)
```

This is algebraically the sum of the per-lot since-open values, so the watchlist row (`StockList.kt:52-55`, merged position) and the P&L row agree exactly.

### 5.3 开仓日期

`Holding.position.entryDate = minᵢ dᵢ`, so the 8g body property `Holding.openDate = parseIsoDate(position.entryDate)` (see [round8g-pnl-open-date.md §3.2](round8g-pnl-open-date.md)) is the **earliest lot date** with no code change there. `今日` / `Today` appears only when the earliest lot is today, which means every lot is today.

### 5.4 YTD (Exact Per-Lot Basis — Chosen)

```
pre  = { i : dᵢ < J }        post = { i : dᵢ ≥ J }
basis_YTD = Σ_{i∈pre} (close_{Y−1} × sᵢ)  +  Σ_{i∈post} cᵢ
ytd       = Gain(value − basis_YTD, basis_YTD)
```

- If `pre` is empty (every lot opened this year): `ytd = open`. This is the `f497711` rule for a single position opened this year.
- If `pre` is non-empty, a **usable** prior-year close is required. If it is missing or not usable, `ytd = null`. The row shows `—` / LoadingBar exactly as today. A partial YTD is **never** shown.
- `openedThisYear = pre.isEmpty()`. `PortfolioScreen.kt:43` requests a year-end close only for holdings with pre-year lots, which is correct.
- **Usability** (replaces `YearEndClose.usable(position, …)`):
  ```kotlin
  fun usable(lots: List<Lot>, tradeDate: LocalDate) = year == tradeDate.year - 1 &&
      lots.filter { it.date < tradeDate.withDayOfYear(1).toString() }.none { l -> l.history.any { it.event.date > fetchedOn } }
  ```
  The Yahoo close is split-adjusted as of `fetchedOn`. A pre-year lot experiences **every** later split, so checking pre-year lots is sufficient. Post-year lots never use the close.

**Why per-lot and not a single basis.** A single basis (for example "all lots use the prior close" or "all use the weighted cost") is wrong whenever lots straddle Jan 1. Fixture: NVDA L1 and L2 are pre-year and L3 was opened 2026-02-10 at $180. Valuing L3 at the 2025 close ($137.50, below what was paid) would invent 20 × (180 − 137.50) = **$850** of phantom YTD loss. Per-lot basis is exactly what each share has gained this year, and it sums correctly into the portfolio total.

### 5.5 Today's P&L (Same-Day Lots)

For each lot, run the `f497711` `returns()` rule on `lot.asPosition()`:
```
sameDayᵢ = (T == dᵢ)
basisᵢ   = uᵢ           if sameDayᵢ          (bought today: basis is what was paid)
         = quote.price  if quote.marketTime < day.regular   (pre-market carry-over, existing rule)
         = quote.previous otherwise
dayᵢ     = sameDayᵢ ? (m × sᵢ − cᵢ) : (m − basisᵢ) × sᵢ
today    = Gain(Σ dayᵢ, Σ basisᵢ × sᵢ)        (null if m == null or any non-same-day basisᵢ == null)
```

- `Returns` for the merged row: `mark = m`, `value`, `day = Σdayᵢ`, `dayPercent = Σdayᵢ / Σ(basisᵢ sᵢ) × 100`, `unrealized = value − Σc`, `unrealizedPercent`, `basisSession` (same for all lots), and **`sameDay = any(sameDayᵢ)`**. `PositionCard`'s `pos_basis_today_entry` caption then appears when any lot was bought today.
- `holding()` keeps `today = mark.day?.let { Gain(it, value − it) }`. `value − Σdayᵢ = Σ basisᵢ sᵢ` exactly, so the existing expression needs no change.

### 5.6 Currency, Nulls, Totals

- Currency is per symbol (one quote), so lots never mix currencies. `totals()` is unchanged: it sums merged holdings, USD only, and uses `position.totalCost` (= Σc).
- Null rules are those of `f497711` applied to the aggregate: no mark → value, today, ytd, and open are all null. No year-end close → ytd null. Lots with `shares ≤ 0` (only possible via verbatim migration of bad data) still count in Σ. The edit table flags them (§6.4).

---

## 6. 编辑持仓 Edit Table (`LotTable.kt`)

### 6.1 Page Structure

`PortfolioScreen(edit = true)` keeps its title row (`positions_title` 持仓 / Positions, `‹ 股票` back or the pane `×`). Below the `Rule()`:

```
┌──────────────────────────────────────────────────────────────┐
│ 持仓 · 3 笔 · 2 只                              (section label) │
├────────┬──────────┬────────┬────────────┬────┬────┤
│ 代码    │   成本价  │   数量  │  持仓日期   │    │    │  header 36dp, sticky
├────────┼──────────┼────────┼────────────┼────┼────┤
│ NVDA   │  115.00  │    100 │ 24/06/03 • │ ⋮⋮ │ 🗑 │  lot row 48dp
│ NVDA   │  118.00  │     40 │ 25/03/14   │ ⋮⋮ │ 🗑 │
│ AAPL   │  210.40  │     15 │ 26/02/10   │ ⋮⋮ │ 🗑 │
│  🔍    │  成本价   │  数量   │   今日      │    │    │  entry row 48dp (no buttons)
└────────┴──────────┴────────┴────────────┴────┴────┘
  Lots save automatically. Long-press ⋮⋮ … (footnote, 11sp secondary)
```

- The section label is `positions_section_lots` = `持仓 · %1$d 笔 · %2$d 只` / `HELD · %1$d lots · %2$d symbols`.
- The `f497711` unheld-watchlist section (`positions_section_unheld` + "+ 添加" rows, `PortfolioScreen.kt:175-184`) is **removed** in edit mode. The magnifier search (pick mode, §6.5) lists the watchlist first, so that path stays one tap away. It stays on the P&L page's empty state (`edit = false && rows.isEmpty()`), unchanged.
- The "not in watchlist" hint and the "+ 自选 / Watch" button from the old rows move to a TalkBack and long-press custom action, `positions_watch`, on the 代码 cell (§6.7). Visually, an unwatched symbol shows a 4 dp `p.secondary` dot after the ticker.
- `• ` after a date marks a split-adjusted lot (§6.4).

### 6.2 Columns, Widths, Typography

Width classes use the `BoxWithConstraints` `maxWidth` of the page content:

| Class | Applies to | Inset (each side) | 代码 | 成本价 | 数量 | 持仓日期 | ⋮⋮ handle | 🗑 delete |
|---|---|---|---|---|---|---|---|---|
| **Compact** `< 480dp` | Fold cover 345, phones, two-pane portrait pane < 480 | 8 dp | 64 dp | weight 0.55 | weight 0.45 | 72 dp | 40 dp | 40 dp |
| **Regular** `≥ 480dp` | Fold inner 1100 (two-pane pane 739), tablets | 16 dp | 112 dp | weight 1 | weight 1 | 144 dp | 48 dp | 48 dp |

- Regular: the table is `widthIn(max = 720.dp)` and starts at the inset (left-aligned, like the P&L table).
- At cover 345: `345 − 16 − 64 − 72 − 80 = 113 dp` → 成本价 **62 dp**, 数量 **51 dp**. Inner pane 739: `739 − 32 = 707 → min(707, 720) = 707`, `707 − 112 − 144 − 96 = 355` → 成本价 **178 dp**, 数量 **177 dp**.
- **Handle and delete hit areas:** 40 × 48 dp on compact. Each button keeps a ≥ 48 dp height. The two are adjacent, and each one's hit rect is its own 40 dp column, so they never overlap. The 40 dp width is a deliberate compact exception. It is justified by the 345 dp budget and matches the visual size of Material's dense icon buttons. TalkBack exposes the same actions as custom actions on the row, so nothing depends on precise taps (§6.7).
- **Cell padding:** 6 dp horizontal (compact) / 8 dp (regular). Text is vertically centered in a 48 dp row (`heightIn(min = 48.dp)`). `0.5dp` `Rule()` between rows, the same as the P&L table.
- **Alignment:** 代码 is start-aligned. 成本价, 数量, and 持仓日期 are **end**-aligned (numbers and dates line up, as on the P&L table).
- **Fonts:** 代码 `16sp` Bold `p.text`. Numbers `14sp` Medium `tnum` `p.text`. Date `13sp` Medium `tnum` `p.secondary`. Header `11sp` SemiBold `p.secondary`, 36 dp high, sticky (`stickyHeader`), background `p.canvas`.
- **Auto-shrink** (non-focused display only): reuse the 8g `FitText` ladder (`13/14sp → 9.5sp`, then compact text, then ellipsis). A focused field never shrinks. It scrolls horizontally inside its cell (single-line `BasicTextField`).

**Display formats (non-focused):**

| Cell | Compact | Regular |
|---|---|---|
| 成本价 | `decimal(unitCost)` with **at least 2 and at most 6 dp**, no currency symbol, no grouping (`115.00`, `0.4412`, `1234.5`→`1234.50`) | Same |
| 数量 | `decimal(shares)` (up to 6 dp, trailing zeros stripped: `100`, `12.5`) | Same |
| 持仓日期 | zh `yy/MM/dd` (`26/02/10`) · en `M/d/yy` (`2/10/26`) | zh `yyyy/MM/dd` · en `MMM d, yyyy` (8g P&L formats) |
| Date == today | `今日` / `Today` | Same |

The column header gives the currency context. A symbol whose quote currency is not USD shows its currency code after the ticker in `11sp` secondary (`SHOP.TO CAD`). Numbers stay bare so the cell stays narrow.

### 6.3 The Entry Row

Always the last row. Addendum 2 §1 defines what happens after a pick.

| Cell | Content | Behaviour |
|---|---|---|
| 代码 | **Magnifier `IconButton`** (`Icons.Default.Search`, 22 dp, `p.accent`), 48 × 48 dp, start-aligned | Opens ticker search in **pick mode** (§6.5). `testTag("lotEntrySearch")`. |
| 成本价 | Empty `BasicTextField`, placeholder `成本价` / `Cost` in `p.tertiary` | Typing allowed even before a symbol is picked (the value is kept). See addendum 2 §1.2. |
| 数量 | Empty `BasicTextField`, placeholder `数量` / `Shares` | Same. |
| 持仓日期 | Placeholder **`今日` / `Today`** in `p.tertiary` (shows the default) | Tap opens the date picker. An unset date is stored as **today** (the venue trade date of the picked symbol, §3.4) at commit. |
| ⋮⋮ / 🗑 | **Empty** (40 + 40 / 48 + 48 dp spacer, so columns align) | The entry row never gets the buttons. |

### 6.4 Editing Existing Lots, Validation, Commit

All 成本价 and 数量 cells are always-editable `BasicTextField`s styled as plain text. Focus shows a 1 dp `p.accent` underline. `KeyboardType.Decimal`. `ImeAction.Next` moves 成本价 → 数量 → the next row's 成本价. On the last lot's 数量 (or the entry row's 数量), `ImeAction.Done` clears focus.

**Parsing (locale-tolerant):**
```kotlin
internal fun parseDecimalInput(raw: String): Double? {
    val t = raw.trim().replace('，', ',').replace('．', '.')       // full-width punctuation from zh IMEs
    val normalized = if (',' in t && '.' !in t && t.count { it == ',' } == 1) t.replace(',', '.') else t   // "12,5" -> "12.5"
    if (!normalized.matches(Regex("[0-9]+([.][0-9]*)?|[.][0-9]+"))) return null    // no grouping, no sign, no exponent
    return normalized.toDoubleOrNull()?.takeIf(Double::isFinite)
}
```

| Field | Valid when | Error text (shown in a 16 dp row-level error strip under the row, `12sp` `colorScheme.error`) |
|---|---|---|
| 数量 | `parseDecimalInput` ≠ null, `> 0`, `≤ 1e9`, **≤ 6 decimal places** | `pos_err_shares` (existing: "请输入大于 0 的持仓数量") |
| 成本价 | ≠ null, **`≥ 0`**, `≤ 1e7`, ≤ 6 decimal places | `pos_err_avg_cost` (existing: "请输入大于或等于 0 的有效成本") |
| 持仓日期 | Valid date, `1970-01-01 ≤ date ≤ today` (venue trade date) | `pos_err_future_date` (existing). The picker already blocks future dates, so this is a guard only. |

- **Cost ≥ 0, not > 0:** the brief says "positive numbers". Zero-cost lots (gifts, RSU grants, spin-offs) are real, `f497711` already accepts 0 with its own error copy, and migrated zero-cost positions must stay editable. Shares must be strictly positive.
- **6 decimal places for cost** (was 4 in `PositionEditor`): split-adjusted lots already carry 6 dp (`roundShares`). A user editing such a lot must be able to retype it unchanged.
- **Commit points:** focus loss, `ImeAction.Next`/`Done`, and page exit. On commit: if the text is valid **and** differs from the stored value, call `store.updateLot(id) { it.copy(unitCost = v, totalCost = it.shares * v, checkedDate = null) }` (or `shares`, which also recomputes `totalCost`). If it is invalid: keep the text and the error and **do not write**. If the user leaves the page or the row scrolls out of composition (`rememberSaveable` keyed by lot id survives scroll), the invalid text is discarded and the cell shows the stored value again.
- **Unchanged retype:** if the parsed value equals the stored value, do not write. This keeps `totalCost` and `checkedDate` byte-identical.
- **Date edit:** the picker's confirm commits at once: `updateLot(id) { it.copy(date = picked, checkedDate = null) }`.
- **Split marker:** a lot with non-empty `history` shows `•` (`p.accent`, 6 dp) after the date. Tapping the date cell opens the picker. The split detail is a TalkBack action and also appears on long-press in a small `AlertDialog` that lists `SplitHistory(lot.asPosition())`. That composable already exists in `PositionCard.kt:114`. Make it `internal`.

### 6.5 Magnifier → Ticker Search (Pick Mode)

- `SearchScreen(app, watchlist, close, detail, view, pick: ((Ticker) -> Unit)? = null)`.
- In pick mode, the screen is shown as a **full-size overlay inside `PortfolioScreen`** (`Box` layer above the table, like `searchDetail` in `MainActivity.kt:302-305`), not as a `MainActivity` page. That way the table's draft state, scroll position, and focus survive. Opening it is `var picking by rememberSaveable { mutableStateOf(false) }`. System back closes it (`BackHandler(picking)`).
- **Pick-mode rows:** tapping a row (or the `Add anyway` manual row) calls `pick(ticker)` then `close()`. The trailing "+ add to watchlist" button and the "Added" badge are hidden. Nothing is added to the watchlist, and nothing opens the stock detail.
- **Pick-mode empty query:** the first section is **`自选股` / `Watchlist`** (`state.tickers`), then the existing suggestions minus duplicates. The common case, "add a lot of something I watch", stays one tap.
- Search field placeholder in pick mode: `lot_search_placeholder` = `搜索代码以添加持仓` / `Search a symbol to add a lot`.

### 6.6 Date Picker

```kotlin
val trade = today(symbol)                                  // venue trade date (§3.4)
val end = trade.toEpochDay() * 86_400_000L
val picker = rememberDatePickerState(
    initialSelectedDateMillis = (current ?: trade).toEpochDay() * 86_400_000L,
    yearRange = 1970..trade.year,
    initialDisplayMode = if (LocalConfiguration.current.screenHeightDp < 480) DisplayMode.Input else DisplayMode.Picker,
    selectableDates = object : SelectableDates {
        override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= end
        override fun isSelectableYear(year: Int) = year <= trade.year
    })
DatePickerDialog(onDismissRequest = close,
    confirmButton = { TextButton(onClick = { picker.selectedDateMillis?.let { commit(LocalDate.ofEpochDay(it / 86_400_000L)) }; close() },
        Modifier.testTag("lotDateConfirm")) { Text(ctx.getString(R.string.action_done)) } },
    dismissButton = { TextButton(onClick = close) { Text(ctx.getString(R.string.action_cancel)) } }) {
    DatePicker(picker, showModeToggle = true)
}
```

- **Landscape / short screens** (`screenHeightDp < 480`, for example Fold cover landscape): open in `DisplayMode.Input` (a text field). The calendar grid does not fit there, and the mode toggle stays available. This is the date-picker counterpart of the earlier landscape Save fix.
- The entry row's date cell also offers **long-press → "设为今日 / Set to today"** (TalkBack custom action as well), which clears a chosen date back to the default.

### 6.7 Keyboard, IME, TalkBack, Layouts

**IME and keyboard.**
- The page uses `Modifier.imePadding()` on the `LazyColumn` container, so the list resizes above the keyboard. When a cell gains focus, `LaunchedEffect(focusedRow) { list.animateScrollToItem(index, scrollOffset = -viewportHeight/3) }` keeps the focused row in the top third.
- There is **no Save footer**, so the earlier landscape problem (a Save button hidden under the IME) cannot recur. Cover landscape (about 345 dp high): the header is sticky (36 dp), the IME takes the rest, and at least the focused row plus one neighbour are visible. Instrumented test §9.2 #7 covers this.
- Hardware keyboard: Tab and Shift+Tab follow the same order as IME Next. Enter = Done.

**TalkBack.**
- Each lot row is a `semantics(mergeDescendants = false)` container with `contentDescription` = `"%1$s，第 %2$d 笔（共 %3$d 笔），成本价 %4$s，%5$s 股，持仓日期 %6$s"` / `"%1$s, lot %2$d of %3$d, cost %4$s, %5$s shares, acquired %6$s"` (`lot_row_a11y`). The date is spoken in the long form (`openDateSpoken`, 8g).
- Each editable cell has its own label: `"成本价，NVDA 第 2 笔"` / `"Cost, NVDA lot 2"` (`lot_cell_cost_a11y`, `lot_cell_shares_a11y`, `lot_cell_date_a11y`). Errors are announced through `semantics { error(text) }`.
- Row custom actions: 上移 / 下移 / 移至顶部 (addendum 2), 删除此笔, 拆股记录 (if any), 加入自选 (if unwatched).
- The entry row's magnifier: `contentDescription = lot_search_placeholder`. Its date cell: `"持仓日期，默认今日"` / `"Acquired date, defaults to today"`.

**Layouts.**
- **Cover 345 dp:** compact class, one column of the table, full width, no horizontal scrolling.
- **Inner 1100 dp two-pane:** `PortfolioScreen` renders in the 739 dp `pnlPane` (`MainActivity` `pnlPane` = true) with the regular class. The watchlist stays in the left pane.
- **Inner portrait two-pane (pane about 515 dp):** regular class (`≥ 480`).
- **Rotation, fold, unfold:** draft rows, picker state, and focused cell are `rememberSaveable`. A width-class change re-lays out without losing text.

### 6.8 PositionCard (Stock Detail)

- The card shows `mergedPosition()` exactly as today. The `pos_metric_shares_avg` line gets a lot-count suffix when `lots.size > 1`: `"%1$s 股 · 均价 %2$s · %3$d 笔"` / `"%1$s sh · avg %2$s · %3$d lots"` (`pos_metric_shares_avg_lots`).
- **"编辑" / "Edit"** (and "+ 添加持仓" when there is no position) opens a `ModalBottomSheet` (`sheetMaxWidth = 720.dp`, `skipPartiallyExpanded = true`, `imePadding()`) containing **`LotTable(symbol = ticker.symbol)`**:
  - Only that symbol's lots are shown.
  - The entry row's 代码 cell shows the **fixed ticker** (secondary color), not the magnifier, because the symbol is known.
  - **Reorder handles are hidden** in this filtered view. Reordering a subset of a global list is ambiguous. Delete (with Undo) stays.
- The split banner (`PositionCard.kt:85-99`) uses the merged `history`/`dismissed` (§2.2). "不再提示" / dismiss calls `store.dismissSplit(symbol, event.id)`.
- `PositionEditor` (and its `positionShares`/`positionCost`/`positionSave`/`positionRemove` tags) is **deleted**. `PositionFlowTest` is rewritten against `LotTable` tags (§9.2).

---

## 7. Strings

Put new keys after `positions_section_held` in both files. Existing `pos_err_*`, `action_done`, `action_cancel`, `action_undo`, `a11y_move_*` are reused.

| Key | en | zh-CN |
|---|---|---|
| `lot_col_symbol` | `Symbol` | `代码` |
| `lot_col_cost` | `Cost` | `成本价` |
| `lot_col_shares` | `Shares` | `数量` |
| `lot_col_date` | `Acquired` | `持仓日期` |
| `positions_section_lots` | `HELD · %1$d lots · %2$d symbols` | `持仓 · %1$d 笔 · %2$d 只` |
| `lot_search_placeholder` | `Search a symbol to add a lot` | `搜索代码以添加持仓` |
| `lot_date_today` | `Today` | `今日` |
| `lot_date_set_today` | `Set to today` | `设为今日` |
| `lot_footnote` | `Changes save automatically. Each row is one purchase; the P&L page combines rows of the same symbol.` | `修改会自动保存。每行为一笔买入；盈亏页会合并同一代码的多笔持仓。` |
| `lot_row_a11y` | `%1$s, lot %2$d of %3$d, cost %4$s, %5$s shares, acquired %6$s` | `%1$s，第 %2$d 笔（共 %3$d 笔），成本价 %4$s，%5$s 股，持仓日期 %6$s` |
| `lot_cell_cost_a11y` | `Cost, %1$s lot %2$d` | `成本价，%1$s 第 %2$d 笔` |
| `lot_cell_shares_a11y` | `Shares, %1$s lot %2$d` | `数量，%1$s 第 %2$d 笔` |
| `lot_cell_date_a11y` | `Acquired date, %1$s lot %2$d` | `持仓日期，%1$s 第 %2$d 笔` |
| `lot_entry_date_a11y` | `Acquired date, defaults to today` | `持仓日期，默认今日` |
| `lot_split_history` | `Split history` | `拆股记录` |
| `pos_metric_shares_avg_lots` | `%1$s sh · avg %2$s · %3$d lots` | `%1$s 股 · 均价 %2$s · %3$d 笔` |

**English column wording:** `Shares` (not "Qty") matches the P&L column `pnl_col_shares` and the existing field label `pos_field_shares`. `Acquired` continues the existing `pos_field_entry_date` ("Acquired Date"). `Cost`, not "Avg Cost", because an edit row is one purchase. **`pos_field_entry_date` "(Optional)/（选填）"** becomes **unused** (the date is mandatory). Delete it together with `pos_sheet_add_title`, `pos_sheet_edit_title`, `pos_field_entry_date_helper`, `pos_save`, and `pos_remove_*`. Confirm with `grep -rn` that `PositionEditor` was their only reference before deleting. Addendum 2 adds the delete and undo strings.

---

## 8. Idle Frames and Performance

- The table has no animation at rest. `animateItem()` runs only during reorder, insert, and delete. `IdleRedrawTest` must record **0 frames** on both the P&L page and 编辑持仓 when idle (§9.2 #10).
- `lots.merged()` is computed once per `MarketState` emission (§2.2), not per recomposition.
- `holding()` is O(lots). It is fine for hundreds of lots.

---

## 9. Tests

### 9.1 Unit (`tests/android/unit/`)

New file **`LotsTest.kt`**, and updates to `PositionsTest.kt` and `PortfolioTest.kt`. Fixed `today = 2026-12-09`, zone `eastern`.

| # | Test | Fixture → Assertions |
|---|---|---|
| U1 | `mergeSumsSharesAndCostAndKeepsFirstAppearanceOrder` | Lots `[AAPL a1, NVDA n1, AAPL a2, NVDA n2]` → `merged().keys == [AAPL, NVDA]`. `NVDA.shares == n1.s + n2.s`. `totalCost == Σc`. |
| U2 | `weightedAverageUsesTotalCostNotUnitCost` | Fixture §9.3 → `avgCost == 19820.0/160 == 123.875`. Also a lot with `unitCost = 33.333333` (rounded) and `totalCost = 100.0`, 3 shares → merged avg `== 33.333333333…` (from totalCost). |
| U3 | `earliestLotDateIsEntryDateAndOpenDate` | Lots dated `2025-03-14, 2024-06-03, 2026-02-10` → `entryDate == "2024-06-03"`. `holding(...).openDate == LocalDate(2024,6,3)`. |
| U4 | `splitAdjustsOnlyLotsOlderThanTheSplit` | NVDA 10:1 on `2024-06-10`. L1 `2024-06-03` 10 @ 1150. L2 `2024-06-10` 40 @ 118 (on the split date). L3 `2025-03-14` 40 @ 118. → L1 = 100 @ 115, history 1 entry, `totalCost` 11500 unchanged. **L2 and L3 unchanged**, empty history. A second `adjust` is a no-op (idempotent). |
| U5 | `checkSplitsStampsPerLotCheckedDate` | Fake `yahoo.splits` counting calls. 2 due lots of one symbol → **1** fetch, `from = min(date)`. Each due lot gets `checkedDate = today`. A lot dated today is not due and is untouched. |
| U6 | `ytdUsesPerLotBasisAcrossJanFirst` | Fixture §9.3, mark 140, 2025 close 137.50 → `basis = 137.50×140 + 3600 = 22850`, `value = 140×160 = 22400`, `ytd.amount == −450`, `ytd.basis == 22850`. `openedThisYear == false`. |
| U7 | `ytdIsNullWhenPreYearLotsLackUsableClose` | Same, `prior = null` → `ytd == null`. `prior.year = 2024` → null. A pre-year lot with history event after `fetchedOn` → null. |
| U8 | `ytdEqualsOpenWhenAllLotsThisYear` | Two 2026 lots → `ytd == open`, `openedThisYear == true`. |
| U9 | `todayPnlSumsSameDayAndCarriedLots` | Lot A `2026-12-09` (today) 10 @ 150. Lot B `2025-03-14` 20 @ 118. previous 145, mark 147 → `day = (147×10 − 1500) + (147 − 145)×20 = −30 + 40 = 10`. `basis = 150×10 + 145×20 = 4400`. `today.percent ≈ 0.2273`. `mark.sameDay == true`. |
| U10 | `sinceOpenIsAdditiveAndMatchesWatchlistRow` | `open.amount == value − Σc` and equals Σ per-lot `(m×sᵢ − cᵢ)` within 1e-9. |
| U11 | `nullMarkNullsEverything` | `quote = null` → value, today, ytd, open all null. Currency `"USD"` for a US venue. |
| U12 | `migratesEachPositionToOneLotPreservingEverything` | v1 `{NVDA: Position(100,118.4,"2024-06-03",11840.0,[split],"NVDA:2024-06-10:10:1","2026-12-08")}` → exactly 1 lot, `id "v1-NVDA"`, and every field equal (§3.2 table). |
| U13 | `migrationFillsMissingOrInvalidDateWithToday` | `entryDate` in `""`, `"garbage"`, `"2026-02-30"`, `"2026-2-10"` → `date == "2026-12-09"`. Other fields are untouched. |
| U14 | `migrationOrderFollowsWatchlistThenAlphabetical` | watchlist `[VOO, QQQ, NVDA]`, held `{TSLA, NVDA, AAPL, VOO}` → order `[VOO, NVDA, AAPL, TSLA]`. |
| U15 | `migrationIsIdempotentAndStoreWritesOnce` | Temp `PreferenceDataStoreFactory`: write raw v1, call `migratePositions` 3×. `positions.v2` raw is identical after calls 1, 2, 3. `positions.v1` raw is unchanged. Reopen the store → same lots. Read-time derivation before the call equals the persisted book. |
| U16 | `corruptV2FallsBackWithoutCrashAndIsBackedUp` | `positions.v2 = "{broken"` + valid v1 → state lots = v1-derived. `addLot(x)` → `positions.v2.corrupt == "{broken"`, and the new v2 contains the v1 lots + x. Repeat for `[]`, `42`, `{"lots":5}`. |
| U17 | `futureVersionIsReadAndRewrittenAsV2` | `{"version":3,"lots":[…],"futureKey":1}` → lots decode. After `updateLot`, the raw has `"version":2` and no `futureKey`. |
| U18 | `compatPositionShimReplacesAllLotsOfSymbol` | 3 NVDA lots, `position("NVDA") { Position(5.0, 10.0, "2026-01-02") }` → 1 NVDA lot, id = first lot's id, at the first lot's index. `position("NVDA") { null }` → no NVDA lots, `yearEnds` has no NVDA. |
| U19 | `parseDecimalInputAcceptsLocaleSeparators` | `"12.5"`, `"12,5"`, `"１２"`→null (full-width digits rejected), `"12，5"`→12.5, `".5"`→0.5, `"1,234.5"`→null, `"-1"`→null, `"1e3"`→null, `""`→null. |
| U20 | `lotValidationBounds` | shares `0`→invalid, `0.000001`→ok, `0.0000001`→invalid (7 dp), `1e9`→ok, `1000000001`→invalid. cost `0`→ok, `10000000.01`→invalid, 6 dp ok, 7 dp invalid. date > today invalid. |
| U21 | `saveYearEndGuardsOnLots` | `saveYearEnd("NVDA", staleLots, close)` after an `updateLot` → not saved. With current lots → saved. |

`PortfolioTest.kt` and `PositionsTest.kt`: wrap each single `Position` in `listOf(Lot(...))` (or call `holding(ticker, listOf(pos.toLot("X")), …)` via a test helper). Every existing expected value must still hold. Single-lot behaviour equals `f497711`.

### 9.2 Instrumented (`tests/android/instrumented/LotTableDeviceTest.kt`)

Each test runs at **345 dp** and **1100 dp**, **zh and en**, unless noted. It uses the `PnlTableDeviceTest` fake Yahoo (replay `2026-12-09`) plus `search(query)` returning `[NVDA, NVDL]` for `"NV"` and `[AMD]` for `"AMD"`.

**Test tags:** `lotHeader_{symbol|cost|shares|date}`, `lotRow_<id>`, `lotSymbol_<id>`, `lotCost_<id>`, `lotShares_<id>`, `lotDate_<id>`, `lotHandle_<id>`, `lotDelete_<id>`, `lotEntryRow`, `lotEntrySearch`, `lotEntryCost`, `lotEntryShares`, `lotEntryDate`, `lotDateConfirm`, `lotPickOverlay`.

1. `editTableRendersFourColumnsAndEmptyEntryRow`: open 编辑持仓 (menu `menu_edit_positions`). Header texts are `代码 / 成本价 / 数量 / 持仓日期` (en `Symbol / Cost / Shares / Acquired`), left to right by bounds. The number of `lotRow_*` equals the number of lots. `lotEntryRow` is last (largest `top`). `lotEntrySearch` is displayed and its `contentDescription` matches. `lotEntryRow` has **no** `lotHandle_*`/`lotDelete_*` descendants. Shot `edit-table-{cover|inner}-{zh|en}`.
2. `magnifierOpensSearchAndEntersTicker`: tap `lotEntrySearch` → `lotPickOverlay` displayed, Watchlist section visible. Type `"AMD"`, tap the AMD row → overlay gone, a new row shows `AMD`, and the new `lotEntryRow` is below it. (Addendum 2 tests the conversion details.) Shot `magnifier-search-{cover|inner}-{zh|en}` (taken with the overlay open and the query typed).
3. `typingCostAndSharesCommitsLot`: after #2, the new row's cost field is focused (IME shown). Type `142.5`, IME Next, `10`, IME Done → `until { lots.any { it.symbol == "AMD" && it.unitCost == 142.5 && it.shares == 10.0 && it.date == "2026-12-09" } }`. Type `12,5` into shares → stored `12.5`. Type `0` → error strip `pos_err_shares` shown, store unchanged.
4. `datePickerOpensAndSetsDate`: tap `lotDate_<id>` → `DatePickerDialog` displayed. Select 2026-02-10 (in Input mode type `02/10/2026`), tap `lotDateConfirm` → the stored date is `2026-02-10`, and the cell shows `26/02/10` (compact zh) / `Feb 10, 2026` (regular en). Future days are disabled (assert `isNotEnabled` on tomorrow's day node). Shot `date-picker-{cover|inner}-{zh|en}`.
5. `emptyDateDefaultsToToday`: entry row: pick NVDA, type cost and shares, do not touch the date → the stored lot `date == "2026-12-09"`. The row shows `今日` / `Today`.
6. `multiLotTickerShowsNRowsInEditAndOneMergedRowOnPnl`: fixture §9.3 → 编辑持仓 shows **3** NVDA rows in persisted order. Open P&L → exactly **one** `pnlScrollRow_NVDA`, `pnlCell_NVDA_shares == "160"`, `pnlCell_NVDA_avg_cost == "$123.88"`, `pnlCell_NVDA_open_date == "2024/06/03"` / `"Jun 3, 2024"`. Shots `pnl-merged-{cover|inner}-{zh|en}` and `edit-multilot-{cover|inner}-{zh|en}`.
7. `landscapeCoverKeepsFocusedRowAboveIme` (cover only, `345×` landscape via `setRequestedOrientation`): focus the last lot's cost → its bounds' bottom ≤ the IME top (`WindowInsets.ime`). Type and Done → committed.
8. `deleteLotRemovesOneRowAndUndoRestores`: delete NVDA L2 → 2 NVDA rows, P&L shares `120`. Undo → 3 rows, L2 back at index 1 with the same id. (Addendum 2 has the full matrix.)
9. `invalidTextIsNeverPersistedAndRevertsOnExit`: type `abc` into a cost → error shown. Back out, reopen → original value shown, store unchanged.
10. `idleFramesZeroOnEditTableAndPnl`: extend `IdleRedrawTest` with `measure("positions")` (open 编辑持仓, wait idle) and keep `measure("pnl")` → **0 frames** each.
11. `positionCardEditOpensFilteredTable` (345, zh): on the NVDA detail tap `编辑` → sheet with 3 rows, no `lotHandle_*`, and the entry row shows `NVDA` (no magnifier).

Update `PositionFlowTest.kt` to drive `LotTable` tags instead of `positionShares`/`positionCost`/`positionSave`/`positionRemove`/`confirmRemovePosition`.

### 9.3 Multi-Lot Fixture (Used by Unit and Instrumented Tests and Shots)

NVDA 10:1 split effective **2024-06-10**. Prices: mark **$140.00**, previous close $138.15, 2025 year-end close **$137.50**.

| Lot | id | Entered as | Date | After split (stored) | totalCost |
|---|---|---|---|---|---|
| L1 | `nvda-1` | 10 sh @ $1,150.00 | **2024-06-03** | **100 sh @ $115.00**, history `[10:1 2024-06-10]` | 11,500.00 |
| L2 | `nvda-2` | 40 sh @ $118.00 | 2025-03-14 | unchanged | 4,720.00 |
| L3 | `nvda-3` | 20 sh @ $180.00 | 2026-02-10 | unchanged | 3,600.00 |
| **Merged** | | | **开仓日期 2024/06/03** | **160 sh, 均价 $123.88** | **19,820.00** |

Derived values (mark 140, trade date 2026-12-09, no lot dated today): market value **$22,400.00**. Since open **+$2,580.00 (+13.02%)**. YTD **−$450.00 (−1.97%)** (basis 22,850). Today **+$296.00 (+1.34%)** (`(140 − 138.15) × 160`, basis `138.15 × 160 = 22,104`).

The P&L shot fixture adds AAPL (1 lot, `2026-02-10`, 15 @ 210.40) and VOO (1 lot, `2025-03-14`, 25 @ 512.30), so the merged row appears among ordinary rows. Existing `PnlTableDeviceTest` fixtures stay single-lot (via the shim), and their 8f/8g expectations are unchanged.

### 9.4 Shot List (`releaseShots=yes`, Dark, output `filesDir/round8g/`, prefix `lots-r8g-`)

| # | File | Width | Locale | State |
|---:|---|---|---|---|
| 1–4 | `edit-table-{cover\|inner}-{zh\|en}.png` | 345 / 1100 | zh, en | Fixture §9.3 + AAPL + VOO. 5 lot rows + empty entry row (magnifier, `成本价`/`数量` placeholders, `今日`). NVDA L1 shows the split `•`. |
| 5–8 | `magnifier-search-{cover\|inner}-{zh\|en}.png` | 345 / 1100 | zh, en | Pick overlay, query `NV`, Watchlist section, no "+" buttons |
| 9–12 | `date-picker-{cover\|inner}-{zh\|en}.png` | 345 / 1100 | zh, en | DatePickerDialog on NVDA L3, 2026-02-10 selected, future days disabled |
| 13–16 | `pnl-merged-{cover\|inner}-{zh\|en}.png` | 345 / 1100 | zh, en | P&L: **one** NVDA row, 160 sh, 均价 $123.88, 开仓日期 2024/06/03 |
| 17–20 | `edit-multilot-{cover\|inner}-{zh\|en}.png` | 345 / 1100 | zh, en | 编辑持仓 with the **3 NVDA lots** (115.00×100 / 118.00×40 / 180.00×20) |

Shots 13–16 and 17–20 are the pair that shows "N rows in the edit table ↔ 1 merged P&L row".

---

## 10. Conformance Checklist

1. Upgrading from `f497711` loses nothing: every position appears as one lot with identical shares, cost, total cost, date (or today if it was missing), split history, dismissed state, and checked date. `positions.v1` is untouched.
2. 编辑持仓 is a 4-column table `代码 | 成本价 | 数量 | 持仓日期` with an empty entry row at the bottom whose 代码 cell is a magnifier.
3. The same symbol can have several rows. The P&L shows one row per symbol with the weighted average cost and the earliest date.
4. Splits adjust each lot only for events after that lot's date. Re-running is a no-op. (superseded by round 8i: also after the lot's `basisDate`)
5. YTD uses the prior close for pre-Jan-1 lots and the lot cost for this-year lots, and is null rather than partial.
6. Every edit saves automatically. Invalid text never reaches the store. The date is never empty.
7. Zero idle frames on 编辑持仓 and P&L. Version stays 0.1.9 (10).
