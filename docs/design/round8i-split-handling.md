# Round 8i: Stock Split Handling — Save As Typed, Adjust Only for Later Splits

Delta spec for app `info.zhuoyin.marketviewer` **v0.1.9 (versionCode 10, unchanged)**, base **`52f9dfd`** (round 8h).
Investigation of the current code: `~/market_viewer_notes/v0.1.9-splits/claude-investigation.md`.
Related docs: [round8g-lots-edit-table.md](round8g-lots-edit-table.md) (编辑持仓 table, `Lot` model, conformance item 4), [positions.md](positions.md), `docs/data-sources.md` § "Stock splits".

Paths are relative to `src/android/app/src/main/java/info/zhuoyin/marketviewer/` unless noted. Line numbers refer to `52f9dfd`.

## 0. Source and Target Behavior

Zhuo (Dec 10 2026, 8:02 AM ET):

> 帮我确定下在编辑仓位时, 不要按当时买入时间之后的所有分拆股票算多少股票, 当时用户输入多少就是多少, 如果已有的仓位那天经历了拆股, 那么自动编辑已有的仓位自动算股票拆股和合股并保存

Target behavior (幕僚长's interpretation; this spec implements exactly this):

1. A save in 编辑持仓 stores exactly the quantity and cost price that the user typed. The app must **not** convert the typed numbers by splits or reverse splits dated after the lot's 持仓日期.
2. For a lot that is already saved, when the stock later splits or reverse-splits (ex-date after the lot was saved), the app automatically adjusts that lot's shares and cost price, keeps total cost unchanged, and persists the change. Forward and reverse splits are both handled. Each lot is handled separately.

### 0.1 What Is Wrong Today

| Path | Today | Problem against target |
|---|---|---|
| New lot (draft commit `LotTable.kt:336-346`, fixed entry row `LotTable.kt:348-366`) | Stores typed values, then immediately runs `app.checkSplits()` | `Lot.adjust` applies every split with `lot.date < split.date <= today`. A backdated lot is rescaled within seconds. Violates 1. |
| Change 持仓日期 of a saved lot (`LotTable.kt:1051-1053`) | `date = iso, checkedDate = null`, then `checkSplits()` | Moving the date before a split that is not in `history` rescales the current numbers. Violates 1. |
| Inline edit of cost/shares (`LotTable.kt:312-334`), on-dispose flush (`LotTable.kt:226-246`) | Stores typed values, `checkedDate = null` | Next poll rescales by any split after `lot.date` that is not in `history` yet. Violates 1 in the rare case where the lot was never checked. |
| Later split on a saved lot (`checkSplits`, `MarketApplication.kt:223-246`) | Adjusts and persists, `totalCost` kept, history recorded | Already matches 2. Keep. |

Root cause: the only lower bound is the lot's 持仓日期. The app has no record of the point at which the user's typed numbers were valid.

---

## 1. Data Model: `basisDate`

### 1.1 New Field

```kotlin
@Serializable
data class Lot(
    val id: String,
    val symbol: String,
    val shares: Double,
    val unitCost: Double,
    val date: String,
    val totalCost: Double = shares * unitCost,
    val history: List<AppliedSplit> = emptyList(),
    val dismissed: String? = null,
    val checkedDate: String? = null,
    val basisDate: String? = null,   // NEW, last field
)
```

| Property | Value |
|---|---|
| Kotlin name | `basisDate` |
| Type | `String?`, ISO `yyyy-MM-dd` |
| JSON key | `"basisDate"` (kotlinx default name; no `@SerialName` needed) |
| Meaning | The venue trade date on which the user last typed this lot's shares or cost. The stored `shares`/`unitCost` are "as of" this date. Splits with ex-date **on or before** this date are already reflected in what the user typed. |
| Default / old JSON | `null`. `lotCodec` has `ignoreUnknownKeys = true; encodeDefaults = true`, so old JSON without the key decodes to `null`, and new JSON always writes the key (`"basisDate":null` for legacy lots). |
| `LotBook.VERSION` | Stays **2**. The change is additive and backward-readable. No migration step. |
| Position (v1) | Unchanged. `migrateLots` (`Positions.kt:84-101`) creates lots with `basisDate = null`. |

Why a date and not an instant: Yahoo split events are calendar days (ex-date in the venue zone, `parseSplits`). `checkSplits` compares them to a venue trade date. A trade date on the same scale is the only comparison that is exact.

### 1.2 Basis Date Function (shared)

Add to `Positions.kt` (or next to `checkSplits` in `MarketApplication.kt`):

```kotlin
/** Venue trade date used for split decisions. Same value as checkSplits' "today". */
internal fun splitTradeDate(state: MarketState, symbol: String, clock: java.time.Clock): LocalDate {
    val ticker = state.tickers.find { it.symbol == symbol } ?: Ticker(symbol, "")
    return resolveVenue(ticker, state.snapshot.quotes[symbol]?.venue ?: VenueInfo()).tradeDate(clock.instant())
}
```

- `checkSplits` must use this function for its `date` (replace the two lines at `MarketApplication.kt:232-233`). Same result as today. This guarantees that the basis stamp and the split "today" use one definition.
- Do **not** use `LotTable.tradeDate(symbol)` (`LotTable.kt:298-305`) for the stamp. It goes through `marketSchedule(...)`, which can return a different date (provider schedule). That function stays as-is for 持仓日期 validation and default.
- Note: for US venues `Venue.tradeDate` rolls to the next day at 21:00 ET (`MarketSchedule.kt:187-191`). A save on Sunday 21:30 ET gets Monday's date. See §2.3.

### 1.3 Pure Helpers (Positions.kt)

```kotlin
/** Splits with ex-date <= cutoff are already reflected in shares/unitCost. */
internal val Lot.splitCutoff: String
    get() = basisDate?.let(::parseIsoDate)?.toString()?.let { maxOf(it, date) } ?: date

/** User typed shares and/or cost on [basis]. Stores the values verbatim. */
internal fun Lot.entered(shares: Double, unitCost: Double, basis: LocalDate): Lot =
    copy(shares = shares, unitCost = unitCost, totalCost = shares * unitCost,
         basisDate = basis.toString(), checkedDate = null)

/** User changed 持仓日期. Does not touch shares/unitCost/totalCost/history. */
internal fun Lot.redated(date: String, basis: LocalDate): Lot =
    copy(date = date, basisDate = basisDate ?: basis.toString(), checkedDate = null)
```

`maxOf` on ISO strings is a correct date comparison (same fixed width). A malformed `basisDate` (hand-edited JSON) falls back to `date`.

### 1.4 Which Actions Set `basisDate`

`basis` below = `splitTradeDate(state, lot.symbol, clock)` evaluated **at the moment of the save** (for `LotTable`, `state` is the composable's current `MarketState` and `clock` is `app.clock`).

| # | User action | Code location | New write | Sets basis? |
|---|---|---|---|---|
| U1 | Commit a draft row (symbol picked via magnifier) | `tryCommitDraft`, `LotTable.kt:336-346` | `lot.copy(basisDate = basis.toString())` on the Lot returned by `LotTableState.commit` (signature of `commit` unchanged) | **Yes**, = basis |
| U2 | Commit the fixed-symbol entry row | `tryCommitFixedEntry`, `LotTable.kt:348-366` | `Lot(..., shares * cost, basisDate = basis.toString())` | **Yes** |
| U3 | Inline edit of cost | `commitLotCost`, `LotTable.kt:312-322` | `it.entered(it.shares, v, basis)` (only inside the existing `v != lot.unitCost` guard) | **Yes** |
| U4 | Inline edit of shares | `commitLotShares`, `LotTable.kt:324-334` | `it.entered(v, it.unitCost, basis)` (inside the `v != lot.shares` guard) | **Yes** |
| U5 | On-dispose flush of pending cost/shares edits | `DisposableEffect`, `LotTable.kt:226-246` | `cur.entered(s, c, basis)` where, inside the `app.scope.launch`, `basis = splitTradeDate(app.store.state.first(), id's symbol, app.clock)` | **Yes** (only when a value actually changed, as today) |
| U6 | Change 持仓日期 of a saved lot via the date picker | `DateTarget.ForLot`, `LotTable.kt:1051-1053` | `it.redated(iso, basis)` | **Only if `basisDate == null`** (keep an existing basis) |
| U7 | Draft/entry-row date pick | `DateTarget.ForDraft` / `ForEntry` | No lot exists yet; the following commit is U1/U2 | (via U1/U2) |

Reasoning for U6 (decision): changing the date does not retype shares or cost, so it must not move an existing basis forward (that could skip a later split that is still pending on the old basis). It must also not move the basis backward (that would rescale typed numbers, violating target 1). For a legacy lot (`basisDate == null`), the user is looking at the lot's current numbers when picking the date. Stamping `basis` then keeps those numbers as they are. Without the stamp, a legacy lot moved to an earlier date would fall back to `cutoff = date` and get rescaled. That is the exact behavior Zhuo rejected.

Because 持仓日期 must be `<=` the trade date at save time (`validDate`), `basisDate >= date` holds for every lot saved by U1–U5. The `maxOf` in `splitCutoff` only matters for U6 when the user later moves 持仓日期 to a date after the stored basis (possible: basis 2026-03-01, date changed to 2026-06-01). In that case splits between basis and the new date are not applied, because a lot bought on 2026-06-01 cannot be affected by a split before that date. So the lot date **stays a lower bound**.

### 1.5 Which Actions Must NOT Change `basisDate`

| Action | Code | Rule |
|---|---|---|
| A1 Automatic split adjustment | `Lot.adjust`, `checkSplits` | `adjust` uses `copy(shares, unitCost, history)` only. `basisDate` is preserved. Do not set it to the split date. Idempotency comes from `history` ids. |
| A2 `checkedDate` stamping | `checkSplits` `.copy(checkedDate = ...)` | Preserved. |
| A3 Dismiss split banner | `MarketStore.dismissSplit`, `MarketStore.kt:134-146` | `copy(dismissed = ...)` only. Preserved. |
| A4 Reorder / move | `MarketStore.moveLot`, drag, a11y actions | Moves the Lot object. Preserved. |
| A5 Delete + undo | `deleteLot` / `restoreLot` (`MarketStore.kt:113`) | Restores the same Lot object. Preserved. |
| A6 v1→v2 migration | `migrateLots` | `null`. |
| A7 Compat shim `MarketStore.position()` (`MarketStore.kt:149-170`, test-only callers) | Builds a Lot from a merged `Position` | Set `basisDate = group.singleOrNull()?.basisDate` (keeps it for single-lot symbols, `null` otherwise). |
| A8 Merged views (`mergedPosition`, `asPosition`) | Read-only | `Position` has no `basisDate`; nothing to do. |

---

## 2. Split Rule

### 2.1 `Lot.adjust`

Replace the lower bound `event.date <= date` with `event.date <= splitCutoff`:

```kotlin
internal fun Lot.adjust(events: List<SplitEvent>, today: LocalDate): Lot {
    val cutoff = splitCutoff
    var result = this
    for (event in events.sortedBy { it.date }) {
        if (event.symbol != symbol || event.date <= cutoff || event.date > today.toString() || /* rest unchanged */
            ...
```

Applied iff **`max(lot.date, basisDate ?: lot.date) < event.date <= today`** and the event id is not already in `history` (all other guards unchanged). The ratio math, rounding (6 dp), `totalCost` preservation, and `AppliedSplit` history record stay unchanged. Reverse splits use the same code (ratio = numerator/denominator < 1; e.g. 1:4 → shares × 0.25, cost × 4).

`Position.adjust` (`Positions.kt:180-195`, no production caller): leave unchanged.

### 2.2 `checkSplits`

In `checkSplits` (`MarketApplication.kt:223-246`):

```kotlin
val date = splitTradeDate(state, symbol, clock)
val venue = ...                                         // still needed for venue.zone
val due = group.filter { it.splitCutoff < date.toString() && it.checkedDate != date.toString() }
...
val earliest = due.mapNotNull { parseIsoDate(it.splitCutoff) }.minOrNull() ?: continue
```

- A lot saved today (`basisDate == today`) is not due, so saving never triggers a fetch for it.
- The `current != lot` guard on the write stays. Because `basisDate` is part of `Lot` equality, a user edit during the fetch still wins.
- Everything else (attempt map, IOException handling, the empty-events quirk) is unchanged.

Catch-up: the rule depends on dates, not on when the app happens to run. If a split happens while the app is closed, the next foreground poll after the ex-date applies it (cutoff < ex-date <= today). No background work is added.

### 2.3 Same-Day Case (save on the ex-date)

Rule: an event whose ex-date **equals** `basisDate` is **not** applied (strict `<`). Default pending confirmation (Q4).

Why: on the ex-date, the quote, the chart and normally the broker's position page are already in post-split units. A user who types numbers on that day most likely types post-split numbers. Applying the split again would multiply them twice. This also matches the existing rule for `lot.date` (a lot dated on the ex-date is not adjusted).

Consequence: a user who types pre-split numbers on the ex-date itself (for example from an old statement) keeps them unconverted. With the US 21:00 ET roll (§1.2), "the ex-date" starts at 21:00 ET the evening before.

### 2.4 Worked Examples (NVDA 10:1, ex-date 2024-06-10)

| Lot | date | basisDate | cutoff | Adjusted? | Stored after poll |
|---|---|---|---|---|---|
| Typed today 10 @ 1,184.00 | 2024-06-03 | 2026-12-09 | 2026-12-09 | No | 10 @ 1,184.00 |
| Saved 2024-06-05, 10 @ 1,150.00 | 2024-06-03 | 2024-06-05 | 2024-06-05 | **Yes** | 100 @ 115.00, total 11,500.00 |
| Saved on 2024-06-10, 100 @ 118.00 | 2024-06-03 | 2024-06-10 | 2024-06-10 | No (same day) | 100 @ 118.00 |
| Legacy (no key), 10 @ 1,150.00, not yet in history | 2024-06-03 | null | 2024-06-03 | Yes (old behavior) | 100 @ 115.00 |
| Legacy, already adjusted (history has the event) | 2024-06-03 | null | 2024-06-03 | No (id dedup) | unchanged |
| Basis 2026-03-01, date moved to 2026-06-01, split 2026-04-01 | 2026-06-01 | 2026-03-01 | 2026-06-01 | No | unchanged |

---

## 3. Remove the Immediate `checkSplits()` Calls

Delete these three lines in `LotTable.kt`:

| Line | Code | After |
|---|---|---|
| 343 | `app.scope.launch { app.checkSplits() }` in `tryCommitDraft` | removed |
| 364 | same, in `tryCommitFixedEntry` | removed |
| 1053 | same, in the `DateTarget.ForLot` branch | removed |

Reason: with §2 these calls are no-ops for the saved lot (a new lot has cutoff = today, a redated lot keeps its basis). Removing them makes it explicit that a save never triggers split math, and saves a network call.

Kept triggers: foreground poll start (`MarketApplication.kt:92`, `launch { checkSplits() }`). This continues to apply later splits to saved lots (target 2). No other trigger is added.

Inline edits keep writing `checkedDate = null` (via `entered`). This is harmless: the lot's cutoff becomes today, so it is not due.

---

## 4. Migration of Existing Lots (no `basisDate`)

There is no record of when existing lots were saved. Options:

| Option | Rule for `basisDate == null` | Consequence |
|---|---|---|
| **M1 (chosen, default pending confirmation)** | Treat as `cutoff = lot.date`, exactly the current rule. Do not write anything at startup. | No change to any stored lot at upgrade. Every lot that was online at least once after saving was already checked by the immediate `checkSplits()`, so its splits since `lot.date` are already in `history`. Nothing new happens for it. A legacy lot that was never checked (saved offline, never polled since) can still be rescaled once by a split after its 持仓日期, as before. The first user edit (U3–U6) stamps a basis and ends this. |
| M2 | Stamp `basisDate = checkedDate` at first load | `checkedDate` is null for many lots (inline edits reset it; the empty-events quirk never sets it). Needs a fallback anyway. Writes to user data at startup. |
| M3 | Stamp `basisDate = today` at first load | Freezes legacy lots. A lot saved before a split that happened while the app was not opened would miss that split, violating target 2. Writes to user data at startup. |

M1 is the only option that writes nothing and never loses a real adjustment.

**Already-adjusted lots are not reverted.** Lots saved under the old code with a backdated 持仓日期 may already contain splits before their save time in `history` (e.g. typed 10 @ 1,184, stored 100 @ 118.40). This round does not revert them. The app cannot tell them apart from lots that were really held across the split. The user can retype the numbers in 编辑持仓 (U3/U4 store them verbatim from then on). Whether a revert tool is wanted is Q3.

This is code behavior only. The implementer must not read, modify, or reset Zhuo's real device data. All testing uses emulator fixtures, and the tests restore the previous store state in `@After`.

---

## 5. UI Text

- `pos_field_entry_date_helper` (zh 「用于自动按该日期之后的拆股或合股调整数量与成本。」, en "Used to auto-adjust shares and cost for stock splits after this date.") is **not shown** in the current app. Round 8g removed it with `PositionEditor` ([round8g-lots-edit-table.md](round8g-lots-edit-table.md) §6, "Delete it together with ..."). `grep -rn entry_date_helper src/` returns nothing at `52f9dfd`. Only `docs/design/language.md:400` and `docs/design/positions.md:70-71` still list it.
- **No string resource changes in this round.** The table has no helper caption, so there is nothing inaccurate on screen.
- Doc fixes (implementer does these, docs only):
  - `docs/design/language.md:400`: mark the row `removed in 8g` (do not delete the row; it documents history).
  - `docs/data-sources.md:100`: replace the last two sentences with: "Shares and cost are stored exactly as entered. The app applies only events with an ex-date after both the entry date and the date the shares or cost were last entered (`basisDate`), up to today, and ignores recorded IDs. A missing response leaves the holding intact."
  - [round8g-lots-edit-table.md](round8g-lots-edit-table.md) §10 item 4: append "(superseded by round 8i: also after the lot's `basisDate`)".
- Split banner and 拆股调整记录 dialog (`pos_split_forward`, `pos_split_reverse`, `pos_split_history_*`): unchanged. They still appear for splits that are applied.
- If Zhuo wants a caption back in 编辑持仓 (Q6), proposed wording (not to be implemented without confirmation):
  - zh: 「按输入的数量与成本保存；之后发生的拆股或合股会自动调整。」
  - en: "Saved exactly as entered. Later splits and reverse splits adjust shares and cost automatically."

---

## 6. P&L Consistency Caveat (fact, no code change)

Live quotes, the 1D chart, history charts and the year-end close are all in post-split units (Yahoo `close` is retro-adjusted for splits). P&L multiplies the current price by the stored shares and compares with `totalCost`. If a user enters a lot dated before a split that has already happened and types the **pre-split** quantity and cost, the app now stores them verbatim. The market value of that lot is then wrong by the split ratio. Example: NVDA 10 @ 1,184.00 dated 2024-06-03, typed on 2026-12-09, mark 140: market value 1,400.00 instead of 14,000.00, so since-open P&L shows −10,440.00 instead of +2,160.00. The app does not detect or correct this. If the user types the current (post-split) quantity and cost, as a broker shows them today, everything is consistent. Which one users are expected to type is Q1.

---

## 7. Tests

### 7.1 Unit Tests (`tests/android/unit/LotsTest.kt`, plus `PositionsTest.kt` where noted)

Use `today = 2026-12-09` (existing constant) and `split = SplitEvent("NVDA", "2024-06-10", 10.0, 1.0)`.

| # | Name | Setup → Assert |
|---|---|---|
| T1 | `cutoffIsMaxOfDateAndBasis` | `Lot(date="2024-06-03", basisDate=null).splitCutoff == "2024-06-03"`; with `basisDate="2026-12-09"` → `"2026-12-09"`; `date="2026-06-01", basisDate="2026-03-01"` → `"2026-06-01"`; `basisDate="garbage"` → date. |
| T2 | `typedLotWithEarlierSplitStaysAsTyped` | `Lot("n","NVDA",10.0,1184.0,"2024-06-03", basisDate="2026-12-09").adjust(listOf(split), today)` equals the input (shares 10, cost 1184, history empty). |
| T3 | `laterSplitAfterBasisAdjustsAndKeepsTotal` | Lot 10 @ 1150, date 2024-06-03, basis 2024-06-05 → 100 @ 115, `totalCost == 11500.0`, 1 history entry, `basisDate` still `"2024-06-05"`. |
| T4 | `splitOnBasisDayIsNotApplied` | basis `"2024-06-10"` → unchanged. |
| T5 | `reverseSplitAfterBasis` | `SplitEvent("XYZ","2026-12-08",1.0,4.0)`, Lot 400 @ 2.50, date 2026-01-05, basis 2026-12-07 → 100 @ 10.00, total 1,000.00. With basis 2026-12-08 → unchanged. |
| T6 | `idempotentViaHistory` | `a = lot.adjust(ev, today)`; `a.adjust(ev, today) == a`. |
| T7 | `perLotIndependence` | Two NVDA lots, same date 2024-06-03, basis 2024-06-05 and 2026-12-09. Only the first is adjusted. |
| T8 | `legacyLotWithoutBasisKeepsOldRule` | Existing `splitAdjustsOnlyLotsOlderThanTheSplit` stays as-is and must pass unchanged (basis null). |
| T9 | `enteredStampsBasisAndStoresVerbatim` | `lot.entered(12.0, 1184.0, LocalDate.of(2026,12,9))` → shares 12, cost 1184, total 14208, basis "2026-12-09", checkedDate null, history preserved. |
| T10 | `redatedKeepsExistingBasis` | basis "2026-03-01": `redated("2024-06-03", today)` keeps "2026-03-01". basis null: sets "2026-12-09". shares/cost/total/history unchanged. Then `adjust(split)` on the redated legacy lot → unchanged. |
| T11 | `jsonRoundTripAndOldJson` | `decodeLots` of a v2 JSON string **without** `basisDate` → `basisDate == null`, other fields intact. Encode a lot with basis, decode → equal. Encoded JSON contains `"basisDate"`. |
| T12 | `checkSplitsSkipsLotsSavedToday` | Store with Lot date 2024-06-03, basis = today. Fake `MarketData.splits` counts calls. `checkSplits(...)` → 0 calls, lot unchanged. Variant: basis 2024-06-05 → 1 call, lot adjusted and persisted (re-read from store), `basisDate` unchanged, `checkedDate == today`. |
| T13 | `checkSplitsLaterSplitAcrossDays` | Clock day 1 = 2026-12-07, lot basis 2026-12-07, event 2026-12-08 (2:1). Run → unchanged (future event), `checkedDate = 2026-12-07`. Clock 2026-12-09 → run → shares ×2, cost ÷2, total unchanged. Run again → no change. |
| T14 | `migratedLotsHaveNullBasis` | Extend `migratesEachPositionToOneLotPreservingEverything`: `basisDate == null`. |
| T15 | `shimKeepsBasisForSingleLot` | `store.position("NVDA") { it!!.copy(shares = 5.0) }` on a single lot with basis → basis kept. |

`LotTableStateTest`: `commit` signature is unchanged, so existing tests compile. No new assertion there (the stamp is added by the caller, covered by T9 and the instrumented tests).

`checkSplitsStampsPerLotCheckedDate` (existing): lots there have no basis → unchanged behavior; must pass as-is.

### 7.2 Instrumented Tests (emulator only)

**Update `PositionFlowTest.addEditConfirmClearAndSplitNote`** (`tests/android/instrumented/PositionFlowTest.kt:45-49`). Today it adds a lot via UI, then sets the date to 2024-06-03 via the store and expects the 10:1 banner. Under 8i the UI-saved lot has basis 2026-12-07, so no adjustment. Change the store update to simulate a lot saved before the split:

```kotlin
app.store.updateLot(lotId) { it.copy(date = "2024-06-03", basisDate = "2024-06-05", checkedDate = null) }
app.checkSplits()
```

Rest unchanged (banner text "Adjusted for 10-for-1 split on Jun 10, 2024").

**New tests in `tests/android/instrumented/LotTableDeviceTest.kt`** (reuse `openEdit`, `resetLots`, `lotsNow`, `untilLots`, `@After restore`). Generalize `shot(name)` to `shot(name, round: String = "r8g")`, writing to `File(app.filesDir, "round${round.drop(1)}")` with prefix `lots-$round-` (8g callers unchanged).

Fake split source (set in each test, cleared by `@After`, which already nulls `testSource`):

```kotlin
var splitEvents: List<SplitEvent> = emptyList()
app.testSource = object : MarketData by app.yahoo {   // app.yahoo before assignment = fixture source
    override suspend fun splits(symbol: String, from: LocalDate, zone: ZoneId, clock: Clock) =
        splitEvents.filter { it.symbol == symbol }
}
```

Capture `val base = app.yahoo` before assigning `testSource`, and delegate to `base` (delegating to `app.yahoo` after assignment would recurse).

**I1 `newLotWithPastDateAndEarlierSplitSavesAsTyped`**
1. Fixture clock `2026-12-09T12:00` (existing `@Before`). `resetLots(emptyList())`. `splitEvents = listOf(SplitEvent("NVDA","2024-06-10",10.0,1.0))`.
2. `openEdit(345, zh = false)`. Pick NVDA via the magnifier (same steps as the existing AMD draft test, query `NV`). In the draft row: cost `1184`, shares `10`.
3. Set the draft date to 2024-06-03 through the picker: click the draft's date cell, then switch the dialog to text input (node with content description containing `text input`, `ignoreCase = true`), `performTextReplacement("06/03/2024")` on the node matching `hasSetTextAction()` inside the dialog, click `lotDateConfirm`. (This path commits the draft, `DateTarget.ForDraft` → `tryCommitDraft`.)
4. `untilLots { it.any { l -> l.symbol == "NVDA" } }`. Then `runBlocking { app.checkSplits() }` (simulates the next poll).
5. Assert stored lot: shares 10.0, unitCost 1184.0, totalCost 11840.0, date "2024-06-03", basisDate "2026-12-09", history empty. Assert UI: `lotCost_<id>` text `1,184.00` (or the table's existing cost format), `lotShares_<id>` `10`, no split marker (assert `lot.history.isEmpty()`; the marker is drawn only when `hasSplit = lot.history.isNotEmpty()`, `LotTable.kt:644`), and the "Split adjustments" a11y action is absent on `lotRow_<id>`.
6. Fallback if the picker text input proves flaky on the emulator: commit the draft with today's date, then call `app.store.updateLot(id) { it.redated("2024-06-03", LocalDate.of(2026,12,9)) }` (the exact helper the picker uses) and continue at step 4. Record which path was used in the test comment.

**I2 `inlineEditStaysAsTyped`**
Seed a legacy-style lot `Lot("nvda-1","NVDA",10.0,1150.0,"2024-06-03")` (no basis, not adjusted, `checkedDate=null`). Open edit, replace shares with `12` (IME action). Wait for store. `checkSplits()`. Assert shares 12.0, cost 1150.0, basis "2026-12-09", history empty.

**I3 `redateDoesNotRescale`**
Seed `Lot("nvda-3","NVDA",20.0,180.0,"2026-02-10", basisDate="2026-02-10")`. Change date via picker to 2024-06-03 (same text-input path or fallback). `checkSplits()`. Assert 20 @ 180, basis still "2026-02-10", history empty.

**I4 `savedLotAdjustsForLaterSplitAndReverseSplit`** (before/after across a split)
1. `app.useReplay("2026-12-07T12:00")`. `splitEvents = listOf(SplitEvent("NVDA","2026-12-08",2.0,1.0), SplitEvent("AAPL","2026-12-08",1.0,4.0))` (fictional test events).
2. Save via UI (entry row / draft): NVDA 20 @ 180.00 dated 2026-02-10; AAPL 40 @ 210.40 dated 2026-02-10. Both get basis 2026-12-07.
3. `checkSplits()` → both unchanged (event is in the future). Screenshot "before".
4. Advance the clock: `app.useReplay("2026-12-09T12:00")`. Relaunch edit (or recompose) and `checkSplits()`.
5. Assert NVDA 40 @ 90.00 total 3,600.00; AAPL 10 @ 841.60 total 8,416.00; each has 1 history entry; basis unchanged ("2026-12-07"). Split marker shown on both date cells. Screenshot "after".
6. `checkSplits()` again → no change (idempotent).

How "a split happens after saving" is simulated: the fake `MarketData.splits` returns an event whose ex-date is after the save day. While the fixed test clock is on the save day the event is in the future and ignored (`event.date > today`). Advancing `app.clock` (via `useReplay`) past the ex-date makes the next `checkSplits()` apply it, exactly as a real poll would after a real split. No real account data and no network split data are used.

---

## 8. Screenshot Plan (emulator, test data only)

Run with `-e releaseShots yes`, Dark theme (as 8g). On device: `filesDir/round8i/`. Pull to **both** `~/market_viewer_notes/v0.1.9-splits/` and `docs/screenshots/v0.1.9-splits/`.

| # | File | Width | Locale | From | State |
|---:|---|---|---|---|---|
| 1–4 | `lots-r8i-typed-{cover\|inner}-{zh\|en}.png` | 345 / 1100 | zh, en | I1 after step 5 | 编辑持仓 with the NVDA lot **10 @ 1,184.00, 2024-06-03**, no split marker, although the fake 10:1 split of 2024-06-10 is active and `checkSplits()` has run |
| 5–8 | `lots-r8i-split-before-{cover\|inner}-{zh\|en}.png` | 345 / 1100 | zh, en | I4 step 3 | NVDA 20 @ 180.00, AAPL 40 @ 210.40, clock 2026-12-07 |
| 9–12 | `lots-r8i-split-after-{cover\|inner}-{zh\|en}.png` | 345 / 1100 | zh, en | I4 step 5 | NVDA 40 @ 90.00, AAPL 10 @ 841.60, split markers; clock 2026-12-09 |
| 13–14 (optional) | `lots-r8i-split-history-cover-{zh\|en}.png` | 345 | zh, en | I4 after step 5 | Long-press NVDA date → 拆股调整记录 dialog: `20 股 @ 180.00 → 40 股 @ 90.00` |

To produce zh and en from one data state: do the interactions in English (the picker's text-input toggle label is English), shoot `en`, then `app.store.changeSettings { it.copy(language = Language.Chinese) }`, wait for idle, shoot `zh`. For widths, repeat per width with `resetLots` between runs.

Evidence note for (b): total cost is not a column in 编辑持仓. State it in the verification write-up from the store asserts (NVDA 3,600.00 before and after; AAPL 8,416.00 before and after). Optionally add a P&L shot pair; P&L market value uses the fixture quote and is not meaningful for the fictional split.

---

## 9. Files to Change (implementer)

| File | Change |
|---|---|
| `Positions.kt` | `Lot.basisDate`; `splitCutoff`, `entered`, `redated`, `splitTradeDate`; `Lot.adjust` lower bound |
| `MarketApplication.kt` | `checkSplits`: `splitTradeDate`, `due` by `splitCutoff`, `earliest` by `splitCutoff` |
| `LotTable.kt` | U1–U6 stamps; remove 3 `checkSplits()` calls |
| `MarketStore.kt` | Shim keeps `basisDate` for single-lot symbol (A7) |
| `tests/android/unit/LotsTest.kt`, `PositionsTest.kt` | T1–T15 |
| `tests/android/instrumented/PositionFlowTest.kt` | basis in the store update (§7.2) |
| `tests/android/instrumented/LotTableDeviceTest.kt` | I1–I4, `shot(name, round)` |
| `docs/data-sources.md`, `docs/design/language.md`, `docs/design/round8g-lots-edit-table.md` | §5 doc fixes |

No string resources, no layout, no version change.

## 10. Conformance Checklist

1. A new lot saved in 编辑持仓 (draft or entry row) keeps the typed shares, cost and total, regardless of splits between its 持仓日期 and the save day, also after the next `checkSplits()`.
2. Inline edits of cost or shares (including the on-dispose flush) are stored verbatim and are not rescaled later by splits on or before the edit day.
3. Changing 持仓日期 never changes shares, cost or total, and never applies a split.
4. A split or reverse split with ex-date after the lot's `basisDate` (and after its 持仓日期), up to today, is applied once per lot at the next foreground poll, persisted, `totalCost` unchanged, history recorded.
5. Re-running `checkSplits()` is a no-op. Lots are adjusted independently.
6. Old JSON without `basisDate` loads; those lots behave exactly as before until the user edits them. No stored lot is changed at upgrade.
7. `LotBook.VERSION` stays 2; versionCode 10 / 0.1.9 unchanged.
8. All unit and instrumented tests above pass on the emulator; 8g/8h tests still pass.

---

## 11. Open Questions for Zhuo

Factual list. Items marked **default pending confirmation** are implemented as stated so the spec is buildable.

| # | Question | Current spec |
|---|---|---|
| Q1 | When entering a lot dated before a split that already happened, should the user type the **post-split** numbers (as the broker shows today) or the **pre-split** numbers from the original trade? The app now stores whatever is typed; pre-split numbers make market value and P&L wrong by the split ratio (§6). | Stores as typed. No warning. |
| Q2 | Existing lots without `basisDate`: keep the old rule (adjust for splits after 持仓日期 not yet in history) until the user edits them? | **Default pending confirmation: M1** (§4). |
| Q3 | Lots already auto-rescaled under the old code for splits before their save time: revert? A manual "undo split adjustment" action? | Not reverted. User can retype. |
| Q4 | Save made on the ex-date itself (incl. US evening after 21:00 ET the day before): are typed numbers post-split? | **Default pending confirmation:** yes, the ex-date split is not applied (§2.3). |
| Q5 | Moving 持仓日期 to after a split that was already applied: undo that adjustment? | Not undone (unchanged from today). |
| Q6 | Show a helper caption in 编辑持仓 explaining the rule? | No caption. Proposed wording in §5 if wanted. |
| Q7 | Editing only the cost (or only the shares) of a lot that has a split pending but not yet applied (app was offline since the ex-date) stamps a new basis, so that split is never applied to the untouched field. Acceptable? | **Default pending confirmation:** acceptable (rare; the foreground poll normally applies the split before the user can edit). |
| Q8 | Adjustment runs only when the app is in the foreground (Stocks or P&L visible). It catches up correctly whenever the app is next opened (the rule depends on dates, not on when it runs). Until then, stored lots are in pre-split units. Background adjustment wanted? | Foreground only (unchanged). |
