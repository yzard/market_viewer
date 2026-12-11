# Round 8j — Re-sorting the P&L table after a price refresh (investigation and design)

Base: local `main` @ 717ad8f (round 8i). Version 0.1.9 (versionCode 10). Read-only investigation: I changed no repo files and ran no builds, Gradle tasks or emulators.

Requirement (Zhuo, 12/10): 「固定住没事, 只要再按下sort, 又会根据当前值sort的话就无所谓」. While the P&L page is open, the row order stays fixed across refreshes. Every header sort tap (升序 → 降序 → 默认 持仓市值降序, and the 持仓市值 asc/desc toggle) must sort by the **latest** values.

---

## 1. Verdict: **LATEST** for every step of the cycle and in every layout

All paths use the same mechanism. A sort tap always changes `sortColumn` or `sortAscending`. That pair is part of the `remember` key. The recomputation then sorts `rows`, and `rows` is rebuilt on every composition from the same `MarketState` object that carries the new prefs. So the re-sort always uses the quotes the screen currently shows, which are at least as new as the quotes at tap time.

### 1.1 Where `rows` comes from (rebuilt on every composition, never cached)

`PortfolioScreen.kt:33-41`
```kotlin
val tickers = state.portfolioTickers()
val rows = tickers.mapNotNull { ticker ->
    ...
    val quote = state.snapshot.quotes[ticker.symbol]
    ...
    holding(ticker, group, quote, market, market?.tradeDate ?: date, state.yearEnds[ticker.symbol])
}
```
`rows` is a plain `val` with no `remember`. Each recomposition builds it from the current `state`.

`state` comes from `MainActivity.kt:61`: `app.screenState.collectAsStateWithLifecycle(...)`. `screenState` (`MarketApplication.kt:47-50`) is defined as:
```kotlin
combine(store.state, live) { state, latest ->
    val quotes = state.snapshot.quotes + latest.filter { (symbol,q) -> q.fetched >= (state.snapshot.quotes[symbol]?.fetched ?: 0) }
    state.copy(snapshot = state.snapshot.copy(quotes = quotes))
}
```
`store.state` (`MarketStore.kt:179-183`) maps one DataStore `Preferences` snapshot into one `MarketState`, with `snapshot` and `pnlTable` side by side. The prefs and the quotes therefore always arrive in **one consistent `MarketState`**. Foreground-poll quotes (`live`) are merged in the same object. A composition can never pair new prefs with an older `rows`.

### 1.2 The frozen order and its keys

`PortfolioScreen.kt:75-83`
```kotlin
var reorder by remember { mutableIntStateOf(0) }
val explicitRefresh: () -> Unit = { reorder++; refresh() }
val order = remember(edit, state.pnlTable.orderKey(rows), reorder) {
    state.pnlTable.sorted(rows).map { it.ticker.symbol }
}
val sorted = if (edit) rows else rows.inOrder(order)
```
`PnlTablePrefs.kt:130-138` `orderKey` = `[sortColumn, sortAscending, symbolSet, nullSortValueSymbolSet]`.

- A price tick changes none of these keys, so `order` (a list of symbols) stays frozen. `inOrder` (`PnlTablePrefs.kt:140-144`) reorders the **current** `Holding` objects, so the numbers update while the order holds. This is the round 8i behaviour and it stays.
- When a key changes, the lambda runs in the same composition and uses that composition's `rows` and `state.pnlTable`. `sorted()` (`PnlTablePrefs.kt:101-108`) compares `col.number(h)` on those current holdings. The result is the latest order.

### 1.3 Header tap → prefs → recomposition (the async part)

`PnlHoldingsTable.kt:225-229`
```kotlin
.clickable(role = Role.Button, onClickLabel = nextAction) {
    update { it.sort(col) }
```
`PortfolioScreen.kt:72-74`: `update` = `app.scope.launch(Dispatchers.Main.immediate) { app.store.updatePnlTable(transform) }`
`MarketStore.kt:56-61`:
```kotlin
data.edit { prefs ->
    val current = prefs.pnlTable()
    val next = transform(current).normalized()
    if (next != current) prefs[pnlTableKey] = PnlTablePrefs.encode(next)
}
```
- The transform runs on the **stored** prefs inside the DataStore transaction, not on the possibly older `layout.prefs`. Only the a11y `isResetTap` announcement (`PnlHoldingsTable.kt:211`) reads `layout.prefs`, and that is cosmetic.
- **A refresh that lands between the tap and the prefs emission:** a quote refresh is also a DataStore write (`MarketApplication.kt:~198`, `store.saveSnapshot`) or a `live` update. Both produce a new `MarketState`. Whatever composition first sees the new `sortColumn`/`sortAscending` sees, in the same object, every quote written before it. The re-sort therefore uses values that are the same as or newer than those at tap time. This is still LATEST. After that re-sort, the order freezes again until the next tap. That is the intended behaviour.
- **A refresh that lands after the emission:** the numbers change and the order stays frozen. This is correct per the requirement.

### 1.4 Can a tap leave the `remember` key unchanged?

`PnlTablePrefs.kt:84-92`:
```kotlin
fun sort(col: PnlColumn): PnlTablePrefs {
    val (defaultColumn, defaultAscending) = defaultSort()
    return when {
        sortColumn != col.id -> copy(sortColumn = col.id, sortAscending = true)   // unsorted -> 升序
        col.id == defaultColumn -> copy(sortAscending = !sortAscending)            // 持仓市值 toggle
        sortAscending -> copy(sortAscending = false)                               // 升序 -> 降序
        else -> copy(sortColumn = defaultColumn, sortAscending = defaultAscending) // 降序 -> 默认
    }
}
```
Each branch changes the `(sortColumn, sortAscending)` pair:
| Step | Before | After | Key changes? |
|---|---|---|---|
| Tap non-default X (unsorted) | (MV, desc) or (Y, *) | (X, asc) | yes, the column changes |
| Tap X again (升序→降序) | (X, asc) | (X, desc) | yes, the direction changes |
| Tap X third time (降序→默认) | (X, desc) | (MV, desc) | yes, because X ≠ MV |
| Tap 持仓市值 (default) | (MV, d) | (MV, !d) | yes |
| MV hidden, default = SYMBOL asc: tap 代码 | (SYMBOL, a) | (SYMBOL, !a) | yes |
| MV hidden: X desc → default | (X, desc) | (SYMBOL, asc) | yes |

- `normalized()` (`PnlTablePrefs.kt:73-76`) rewrites the sort only when the sort column is unknown or hidden. A header that can be tapped is visible (`PnlTableHeader` renders only visible columns), so `normalized()` never undoes a tap. Hiding the active sort column from the column sheet does trigger the fallback. That also changes the key and re-sorts by the latest values, which is correct.
- `next != current` (`MarketStore.kt:60`) never suppresses a header-tap write, because the pair always differs.
- `remember` caches only the **last** key. Returning to a key seen earlier, such as the third tap back to (MV, desc), still recomputes, because it differs from the immediately previous key (X, desc).

**Theoretical residual, not a requirement failure.** If two or more taps have their DataStore emissions applied in the *same* composition frame **and** the taps net out to the starting pair, the key is unchanged and the old frozen order stays. Examples: a double tap on 持仓市值 (desc→asc→desc), or three taps on X within one frame. The sort indicator would also show "unchanged", and the next tap re-sorts by the latest values. For a human this needs taps faster than a DataStore write plus one frame (a few ms to tens of ms, against human inter-tap gaps of at least ~100 ms), so I treat it as non-reachable in practice. **Test implication:** connected tests must wait for each prefs emission and for idle between taps (`until {…}` + `waitForIdle`). Back-to-back `performClick`s could make the test itself hit this edge.

### 1.5 Edit mode, pane vs overlay, cover vs inner

- **编辑持仓 / Positions (`edit = true`):** `PortfolioScreen.kt:102-109` renders `LotTable`, which has no sort header. `sorted` is unused (`if (edit) rows`). `edit` is part of the `remember` key, so if the page switches between Positions and P&L, `order` is recomputed from the latest values. Not applicable to header sorting.
- **There is only one P&L list.** `PortfolioScreen(` has one call site, `MainActivity.kt:285`, used for both the cover/narrow overlay (`pnlPane = false`) and the inner/wide side pane (`pnlPane = wide && page == "PnL"`, `MainActivity.kt:227`). `holding(` has one caller (`PortfolioScreen.kt:40`). `pnlTable.sorted(` has one production caller (`PortfolioScreen.kt:81`). `PnlTableHeader`/`PnlHoldingRow` are used only at `PortfolioScreen.kt:170-172`. The widget and the stock list do not render a sorted P&L table.
- A fold or unfold that switches overlay ↔ pane may recreate `PortfolioScreen`, because the scrim `if (!pnlPane) Box(...)` at `MainActivity.kt:277` shifts the slot. Recreating re-runs `remember` from the current `rows`, which gives a fresh latest sort. That is not stale either.

### 1.6 Verdict table

| Step | Cover 345dp (overlay) | Inner 1100dp (pane) |
|---|---|---|
| Non-default column 1st tap (升序) | LATEST | LATEST |
| 2nd tap (降序) | LATEST | LATEST |
| 3rd tap (默认 持仓市值降序) | LATEST | LATEST |
| 持仓市值 toggle asc/desc | LATEST | LATEST |
| Price refresh with no tap | FROZEN (numbers update) ✔ | FROZEN ✔ |
| Positions/编辑持仓 | n/a (no sort header) | n/a |

---

## 2. Existing tests and the gaps

- `tests/android/unit/PnlTableTest.kt:339-365` `orderKeyIgnoresPriceTicks…`: the key is equal across a price tick and differs on a column/direction change (only for `sort(PRICE)` from the default and `sort(MARKET_VALUE)`). **Gap:** it does not prove that *every* cycle transition changes the key (the 3rd tap back to default, the MV-hidden SYMBOL default).
- `PnlTableTest.kt:367-381` `inOrder…`: frozen sequence, drop and append. OK.
- `PnlTableTest.kt:383-409` `frozenOrderHoldsAcrossPriceSwapUntilReordered`: re-implements the freeze and re-sort by hand. It never exercises the composable or a header tap.
- `tests/android/instrumented/RefreshNavigationDeviceTest.kt:247-291` N1: the order stays frozen across 3× `app.refresh()` + ≥2 polls, and the NVDA value changes. **Gap:** no header tap after the refresh.
- `tests/android/instrumented/PnlTableDeviceTest.kt:249-280` `headerThirdTapRestoresDefault` and `:282-289` `marketValueHeaderTogglesOnly`: the tap cycle on **static** quotes (fixture `:49-73`). They assert prefs and, for the reset, VOO above NVDA, which is the same as page-open order. **Gap:** quotes never change, so a stale sort and a latest sort look identical. Only the reset step checks row order at all.
- `PnlTableDeviceTest.kt:198-223` `openDateHeaderSortsChronologically`: open date does not depend on price.

**Missing:** a connected test in which, after the page opens, each refresh makes the latest-value order differ from (a) the page-open order, (b) the previous refresh's order and (c) the frozen order on screen. It must assert the visible row order after each of: 升序, 降序, 默认, MV asc, MV desc. It must also assert the frozen order between each refresh and the following tap.

---

## 3. Test design

### 3.1 Connected test: `PnlResortDeviceTest.kt` (new, `tests/android/instrumented/`)

Copy the harness from `RefreshNavigationDeviceTest.kt`: `TickingClock` (`:29-37`), save and restore of `saved` (`:46`, `:226-244`), `clearAppLive()` (reflection on `MarketApplication.live`, `:95-101`), `resetLots()` (`:103-107`), `prepareViewport()` (`:131-154`), `cellText()` (`:111-117`) and `shot()` (`:119-129`, prefix changed to `pnl-resort-r8j-`, out dir `filesDir/round8j-resort`). Use only fixture tickers and lots. Restore the user's state in `@After`, as both existing tests do. This touches only the instrumentation app's DataStore (the `FixtureApplication` test runner), never Zhuo's device data.

**Deterministic quote injection.** `FixtureApplication.testSource` (`tests/android/instrumented/MarketTestRunner.kt:34-35`, overriding `yahoo`):
```kotlin
private val phase = AtomicReference("A")
app.testSource = object : MarketData {
    override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) =
        quotesFor(phase.get(), clock).filterKeys { k -> tickers.any { it.symbol == k } }   // same for poll (liveOnly) and refresh
    override suspend fun quote(ticker: Ticker): Quote? = null
    override suspend fun history(symbol: String, range: ChartRange) = app.replay
    override suspend fun search(query: String) = emptyList<Ticker>()
    override suspend fun news() = emptyList<Article>()
    override suspend fun yearEnd(symbol: String, date: LocalDate, zone: ZoneId) = YearEndClose(2025,"2025-12-31", 100.0, date.toString())
}
```
`quotesFor` stamps `fetched = clock.millis()` with the `TickingClock`, so each new phase wins the `fetched >=` merge in `screenState` (`MarketApplication.kt:48`) and in the poller (`MarketApplication.kt:~100`). Foreground polls during a phase return the *same* prices, so they cannot introduce a nondeterministic re-order or value. Advance a phase with:
```kotlin
fun advance(to: String) {
    phase.set(to)
    runBlocking { app.refresh() }                       // MarketApplication.kt:155 -> store.saveSnapshot
    ui.waitUntil(6000) { cellText("NVDA", "price") == formatPrice(P[to]!!["NVDA"]) }   // the UI shows the new values
    ui.waitForIdle()
}
```
(Alternative with no network path: `runBlocking { app.store.saveSnapshot { it.copy(quotes = quotesFor(to, app.clock)) } }` after `clearAppLive()`. That is also deterministic, but `app.refresh()` exercises the real refresh path, so I prefer it.)

**Fixture.** Four holdings, one lot each (basisDate `2026-12-09`, `Interval.Manual`): NVDA 100 sh, VOO 25 sh, QQQ 12 sh, AAPL 40 sh. Price phases (I checked every condition below with a script):

| Phase | NVDA | VOO | QQQ | AAPL | Market value (NVDA/VOO/QQQ/AAPL) |
|---|---|---|---|---|---|
| A (page open) | 138.81 | 669.37 | 590.20 | 245.10 | 13881 / 16734 / 7082 / 9804 |
| B | 700 | 100 | 300 | 50 | 70000 / 2500 / 3600 / 2000 |
| C | 60 | 500 | 900 | 200 | 6000 / 12500 / 10800 / 8000 |
| D | 20 | 300 | 100 | 400 | 2000 / 7500 / 1200 / 16000 |
| E | 200 | 40 | 1500 | 80 | 20000 / 1000 / 18000 / 3200 |
| F | 50 | 800 | 100 | 300 | 5000 / 20000 / 1200 / 12000 |

**Script (run at 345 zh, 345 en, 1100 zh, 1100 en; prefs reset to `PnlTablePrefs()` each time):**

| # | Action | Assert visible order (top→bottom by `pnlScrollRow_*` `.top`) | Why this ordering is a strong check |
|---|---|---|---|
| 0 | Open P&L (phase A) | VOO, NVDA, AAPL, QQQ (MV desc) | baseline |
| 1 | `advance("B")` | **still** VOO, NVDA, AAPL, QQQ; NVDA price cell = 700.00 | frozen (a live MV desc would be NVDA, QQQ, VOO, AAPL) |
| 2 | Tap 价格 (1st, 升序) | **AAPL, VOO, QQQ, NVDA** | ≠ price asc by A (NVDA, AAPL, QQQ, VOO) ≠ frozen |
| 3 | `advance("C")` | still AAPL, VOO, QQQ, NVDA | frozen (live would be NVDA, AAPL, VOO, QQQ) |
| 4 | Tap 价格 (2nd, 降序) | **QQQ, VOO, AAPL, NVDA** | ≠ desc by A (VOO, QQQ, AAPL, NVDA), ≠ desc by B (NVDA, QQQ, VOO, AAPL) |
| 5 | `advance("D")` | still QQQ, VOO, AAPL, NVDA | frozen |
| 6 | Tap 价格 (3rd, 默认 持仓市值降序) | **AAPL, VOO, NVDA, QQQ** | ≠ MV desc by A (VOO, NVDA, AAPL, QQQ), ≠ by C (VOO, QQQ, AAPL, NVDA) |
| 7 | `advance("E")` | still AAPL, VOO, NVDA, QQQ | frozen (live NVDA, QQQ, AAPL, VOO) |
| 8 | Tap 持仓市值 (升序) | **VOO, AAPL, QQQ, NVDA** | ≠ MV asc by A (QQQ, AAPL, NVDA, VOO), ≠ by D |
| 9 | `advance("F")` | still VOO, AAPL, QQQ, NVDA | frozen |
| 10 | Tap 持仓市值 (降序) | **VOO, AAPL, NVDA, QQQ** | ≠ MV desc by A, ≠ by E (NVDA, QQQ, AAPL, VOO), ≠ frozen |

After each tap:
1. `until { prefs matches }`, using the same helper as `PnlTableDeviceTest.kt:40`.
2. `ui.waitUntil(6000) { visibleOrder() == expected }`. On timeout, fail with the actual order and the stale candidates in the message.
3. Assert the header's `contentDescription` has the expected 升序/降序 state (`pnl_a11y_sorted_*`).
4. `waitForIdle` before the next action. Never issue two taps without waiting in between (see §1.4).

The frozen checks after each `advance` also wait through at least one poll (`pollStatus.success` increments, using the pattern from `RefreshNavigationDeviceTest.kt:156-189`). That proves a background poll does not re-sort either.

**Tapping off-screen headers on the cover display.** At 345dp, 价格/持仓市值 lie to the right of the frozen 代码 column. Use the existing swipe on a row (`PnlTableDeviceTest.kt:255-258`) until `pnlHeader_price` / `pnlHeader_market_value` is displayed, then `performTouchInput { click() }`. `performSemanticsAction(SemanticsActions.OnClick)` is an acceptable fallback, because it invokes the same `clickable` lambda.

`visibleOrder()`: `listOf("NVDA","VOO","QQQ","AAPL").sortedBy { bounds("pnlScrollRow_$it").top }`. Four rows fit below the summary at 840dp height on both widths. If a row is not composed, `performScrollToNode(hasTestTag("pnlScrollRow_$sym"))` first.

### 3.2 Unit tests (add to `tests/android/unit/PnlTableTest.kt`)

1. `everySortTapChangesOrderKey`: for each prefs state in {every visible column × asc/desc} × {MV visible, MV hidden}, and each visible column `col`: `assertNotEquals(p.orderKey(rows), p.sort(col).normalized().orderKey(rows))`. This proves the `remember` key always changes, so a tap always re-sorts and cannot be ignored silently (including the 3rd-tap → default and the SYMBOL default).
2. `cycleAfterPriceChangeSortsByNewValues`: model the screen memo in the test (`var key; var order; fun show(p, rows) { if (p.orderKey(rows) != key) { key = …; order = p.sorted(rows).symbols }; return rows.inOrder(order) }`). Then run the §3.1 script with phases A–F and assert the same expected orders. This is a cheap JVM mirror of the device test. It documents the contract but does not replace the connected test, because it re-implements `PortfolioScreen.kt:80-83`.

---

## 4. Fix

**No production code change is needed.** At 717ad8f, a header sort tap after a refresh already sorts by the latest values at every cycle step and in both layouts. Round 8j only needs the tests in §3 and the screenshots in §5.

(Optional hardening, **not recommended** for 8j: closing the §1.4 same-frame double-tap edge would need a tap-scoped bump of `reorder` after `updatePnlTable` completes. Done naively, that either re-sorts on every resize/move `update` or causes a one-frame re-sort by the old prefs. The edge cannot be reached at human tap speed, so leave the code as it is.)

Split handling (round 8i `basisDate` scheme) is untouched and out of scope.

---

## 5. Screenshot plan (zh)

Captured by the connected test with `-e releaseShots yes` (via `captureReleaseFrame`, as in `RefreshNavigationDeviceTest.kt:119-129`), dark theme, language 中文. Pull from the device to `~/market_viewer_notes/v0.1.9-pnl-resort/` and copy to `docs/screenshots/v0.1.9-pnl-resort/`. `{vp}` ∈ {`cover` (345dp), `inner` (1100dp)}.

| File | Moment | Visible proof |
|---|---|---|
| `pnl-resort-r8j-01-open-{vp}-zh.png` | P&L 总体盈利 just opened (phase A) | 持仓市值↓: VOO, NVDA, AAPL, QQQ |
| `pnl-resort-r8j-02-refreshed-frozen-{vp}-zh.png` | after `advance("B")` | same order, NVDA 价格 700.00 / 市值 70,000 at the top-but-one row (frozen, numbers changed) |
| `pnl-resort-r8j-03-price-asc-{vp}-zh.png` | 价格 tap 1 (升序) | AAPL, VOO, QQQ, NVDA by B prices; header shows 升序 |
| `pnl-resort-r8j-04-refreshed-frozen-asc-{vp}-zh.png` | after `advance("C")` | order unchanged, prices C |
| `pnl-resort-r8j-05-price-desc-{vp}-zh.png` | 价格 tap 2 (降序) | QQQ, VOO, AAPL, NVDA by C prices |
| `pnl-resort-r8j-06-refreshed-frozen-desc-{vp}-zh.png` | after `advance("D")` | order unchanged, prices D |
| `pnl-resort-r8j-07-default-mv-desc-{vp}-zh.png` | 价格 tap 3 (恢复默认 持仓市值降序) | AAPL, VOO, NVDA, QQQ by D values |
| `pnl-resort-r8j-08-mv-asc-{vp}-zh.png` | after `advance("E")`, then tap 持仓市值 | VOO, AAPL, QQQ, NVDA |
| `pnl-resort-r8j-09-mv-desc-{vp}-zh.png` | after `advance("F")`, then tap 持仓市值 | VOO, AAPL, NVDA, QQQ |

On the cover display, swipe horizontally so the 价格/持仓市值 columns are on screen before each shot, because the sort column must be visible. Use English variants only for test runs, not for screenshots, unless asked.

---

## Summary

- **Verdict: LATEST.** Every header tap (升序, 降序, 默认 持仓市值降序, and the 持仓市值 toggle) re-sorts by the current post-refresh values on both cover (overlay) and inner (pane). Both layouts use the one call site `MainActivity.kt:285`. Between taps, the order stays frozen across refreshes as designed.
- **Why:** `rows` is rebuilt every composition from `state.snapshot.quotes` (`PortfolioScreen.kt:33-41`). `state` is one combined `MarketState` carrying both quotes and `pnlTable` (`MarketApplication.kt:47-50`, `MarketStore.kt:179-183`). Every `sort()` branch changes `(sortColumn, sortAscending)` (`PnlTablePrefs.kt:84-92`), which is part of `orderKey` (`:130-138`). That forces `remember` (`PortfolioScreen.kt:80-82`) to recompute `sorted(rows)` from the current rows. `normalized()` and `next != current` (`MarketStore.kt:56-61`) never cancel a header tap. Positions/编辑持仓 has no sort header. The only residual is a same-frame multi-tap that nets to no change, which humans cannot reach.
- **Test gap:** the existing tap-cycle tests use static quotes (`PnlTableDeviceTest.kt:249-289`), and the refresh tests never tap (`RefreshNavigationDeviceTest.kt:247-291`).
- **Test plan:** add the new connected test `PnlResortDeviceTest`. It uses `testSource` (`MarketTestRunner.kt:34-35`) with an `AtomicReference` price phase and `app.refresh()`, with fixture phases A–F that make the expected order differ from the page-open, previous and frozen orders at every step. It asserts the frozen order after each refresh and the new-value order after each of the five taps, at 345/1100 × zh/en, waiting for prefs and idle between taps. Also add two unit tests: every tap changes `orderKey`, and a JVM mirror of the script.
- **Fix:** none needed. Split handling is untouched.
- **Screenshots:** `pnl-resort-r8j-01…09-{cover,inner}-zh.png` (open → refreshed and frozen → 升序 → frozen → 降序 → frozen → 默认 → 持仓市值升序 → 持仓市值降序), saved to `~/market_viewer_notes/v0.1.9-pnl-resort/` and `docs/screenshots/v0.1.9-pnl-resort/`.
