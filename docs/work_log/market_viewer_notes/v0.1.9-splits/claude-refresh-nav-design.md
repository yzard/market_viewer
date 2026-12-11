# Round 8i addendum: price refresh must not navigate (investigation and design)

Author: Claude Code (investigator and designer). Base: local `main` @ `d09d672`, with agy's uncommitted round 8i split work in the tree.
Scope: read-only. I did not modify, stash, build or commit anything in the repo. I did not use the emulator or any device.
Line numbers refer to `HEAD` (`git show HEAD:<file>`). None of the files cited for this bug are in agy's diff, so the working-tree numbers are the same.

Bug report (Zhuo, 12/10 about 08:2x ET): 「实时价格更新会把我在任何页面（例如编辑仓位、看总体盈利）拉回到个股实时价格的页面……应该在后台更新，而不是把我强行拉回到个股的看盘」

---

## 1. Root cause

### 1.0 Result in short

- **No refresh or poll code path writes navigation state.** I checked every writer of `page`, `explicit`, `opened`, `searchDetail` and `edit`. All are user-input handlers, except one `LaunchedEffect(Unit)` that only handles `News` (§1.2). Activity recreation, intents, widgets and process resets are ruled out (§1.3).
- **The defect that produces exactly this symptom:** the P&L / 编辑持仓 card does not block touch input.
  - Compose passes a touch to the sibling *underneath* when the top sibling has no pointer-input node at that point.
  - The card is an opaque `Box` with only a `background`. Underneath it is either an invisible full-screen scrim whose `onClick` is `closePage` (cover), or the hidden 个股 detail pane (inner).
  - So a tap, or a short drag below touch slop, on any static part of 盈亏 / 持仓 (title, rule, summary text above the list, or the empty space below a short holdings list) closes the page and drops Zhuo back on 个股看盘.
  - Settings and Search already block touches. P&L / Positions (added later in `48e45e7`) do not. That is why the report names exactly 编辑持仓 and 看总体盈利.
- **Why it feels like the refresh does it:** live updates move content just before the tap lands (§1.4). By default P&L re-sorts by market value on every tick, and loading placeholders change heights. A tap aimed at a row, or just below the last row, can land on empty card space.
- **Separate refresh-caused regression on P&L (no navigation): scroll and row position are not kept.** Rows re-sort on every price tick (default sort = Market value ↓, a live column). LazyColumn keeps the first visible *key* anchored, so rows shuffle and the viewport follows a moving row (§1.5).
- Before shipping, confirm the repro with Zhuo: did he touch the screen, even a scroll attempt, just before the jump? §2 gives an emulator repro that fails on current `main`.

### 1.1 How pages are modelled (no NavHost)

There is a single activity and no Navigation component. All "navigation" is `rememberSaveable` state in `MarketScreen`:

`src/android/app/src/main/java/info/zhuoyin/marketviewer/MainActivity.kt:90-92,123-127`
```kotlin
var page by rememberSaveable { mutableStateOf("Stocks") }   // "Stocks" | "PnL" | "Positions" | "Settings" | "Search" | "News"
var edit by rememberSaveable { mutableStateOf(false) }      // watchlist edit mode
var explicit by rememberSaveable { mutableStateOf(false) }  // cover: detail opened
var opened by rememberSaveable { mutableStateOf<Ticker?>(null) }
var preview by rememberSaveable { mutableStateOf<Ticker?>(null) }
```
and `searchDetail` (`MainActivity.kt:168`) is the detail pushed over Search or P&L.

| Page | Where | Notes |
|---|---|---|
| 股票列表 (watchlist) | `StockList`, `MainActivity.kt:229-241` | always composed; on cover it is hidden under the detail |
| 个股看盘 (detail) | `StockDetail`, `MainActivity.kt:243-260` | cover: `explicit`; inner: always shown on the right |
| 盈亏 (P&L) | `PortfolioScreen(edit=false)`, `MainActivity.kt:283-285` | cover: full-screen card over a scrim; inner: `pnlPane` over the detail |
| 编辑持仓 (Positions) | `PortfolioScreen(edit=true)` → `LotTable` | same container as P&L |
| 个股 编辑持仓 sheet | `PositionCard` → `SymbolLotsSheet` (`PositionCard.kt:43,107-109`) | `ModalBottomSheet` over the detail |
| P&L → 个股 | `searchDetail` → `StockDetail(origin="PnL")`, `MainActivity.kt:303-305` | |

### 1.2 Every writer of navigation state (verified)

`grep -n "page = \|explicit = \|searchDetail = \|edit = " MainActivity.kt`:
- `:135-138` `openDetail`: list-row tap, search result, or "view" only.
- `:181` `LaunchedEffect(Unit) { if (page == "News") page = "Stocks" }`: News only.
- `:182` `closePage = { page = "Stocks"; searchDetail = null }`, called from:
  - `:191-198` BackHandler
  - `:236` / `:238` StockList row tap and edit toggle (only when `pnlPane`)
  - `:278` **scrim `clickable(onClick = closePage)`**
  - `:284` PortfolioScreen `close` (its buttons and discard dialog, `PortfolioScreen.kt:65-67,86,89,203`)
  - `:286`, `:288-291` Settings and Search
- `:188` `closeDetail`; `:250-253` `markRead` pointer handler (inner) sets `explicit`/`opened`.

None of these is reachable from `app.refresh()`, `app.poll()`, `persistQuotes()`, `checkSplits()`, the widget workers or `screenState` emissions. Refresh only writes `MarketStore` / `live` / `busy` / `pollStatus` (`MarketApplication.kt:45-122,155-220`).

### 1.3 Candidates ruled out (with evidence)

- **NavHost / back-stack rebuild:** there is no NavHost (§1.1).
- **`key()` around the screen keyed on quote state:** the only `key()`s are `key(ticker.symbol)` (`MainActivity.kt:246,303`). Symbols do not change on refresh.
- **Composition dropped and rebuilt (which would reset `rememberSaveable`):**
  - `setContent` returns early only while `state == null` (`MainActivity.kt:61-62`).
  - `screenState` is a `combine` that never emits null (`MarketApplication.kt:47-50`), and `collectAsStateWithLifecycle` keeps its last value.
  - Changes to `remember(language, config)` and `CompositionLocalProvider` (`:71-74`) recompose; they do not dispose.
- **Activity recreation:**
  - Nothing calls `recreate()`, `setApplicationLocales`, `Locale.setDefault` or `updateConfiguration`. `localized()` uses `createConfigurationContext` (`Language.kt:16-20`).
  - Fold and resize changes are in `configChanges` (`AndroidManifest.xml:6`).
  - Even a recreation would restore `page` (`Ticker` is `java.io.Serializable`, `Models.kt:7`).
- **Widget, alarm or notification intents:**
  - Only a *user tap* on a widget row starts `MainActivity` (`StockWidget.kt:289-291,449-455`, `CLEAR_TOP|SINGLE_TOP`; `onNewIntent` is not overridden).
  - Refresh alarms and work target `RefreshReceiver` / `QuoteWorker` (`WidgetRefresh.kt:24-25,141-190`) and never start an activity. `QuoteWorker`'s foreground notification has no content intent.
- **Effects keyed on quotes that navigate:**
  - Poll `LaunchedEffect(lifecycle, watching, liveSymbols, manual)` (`MainActivity.kt:172-179`) only polls.
  - `LaunchedEffect(wide, ticker)` (`:161-163`) only writes `opened` while `wide && explicit`.
  - `LaunchedEffect(preview, state.tickers)` (`:164-167`) only adopts an added preview.
  - StockDetail effects (`StockDetail.kt:62-154`) only load charts.
- **`StockList` auto-opening a row:** `openTicker` is only called from the row's tap (`StockList.kt:39,112`).
- **Pager state taken from quotes:** `TradeDayPager` keeps its own `rememberPagerState` (`TradeDayPager.kt:41`). It only moves on user or a11y actions (`:53-58`).
- **ViewModel or process resets:** there is no ViewModel. State lives in `MarketApplication` and `MarketStore` (DataStore).
- **In-progress edits on 编辑持仓 lost by recomposition alone:**
  - No. `LotTable` keeps drafts in `rememberSaveable(..., LotTableStateSaver)` (`LotTable.kt:211`) and inline text in `costEdits`/`sharesEdits` (`:223-224`, flushed on dispose `:226-249`).
  - Fields take their text from those maps, so a store emission does not overwrite typing.
  - Edits are lost only when the page is *disposed*, which is what the tap-through causes (§1.4c).

### 1.4 The actual navigation defect: covered pages leak touches

**(a) Hit testing.** In Compose, overlapping siblings in a `Box` are hit-tested from the top down. The search goes on to the sibling below when the top one has **no pointer-input node** under the finger. A `background` is not a pointer-input node. The codebase knows this and blocks pass-through elsewhere with an empty `pointerInput`:
- `Overlays.kt:53` (Settings): `Column(Modifier.fillMaxSize().background(...).pointerInput(Unit) {}...`
- `Overlays.kt:273` (Search): `Column(Modifier.fillMaxSize().background(...).pointerInput(Unit) {})`
- `StockDetail.kt:163` (detail over the list): `BoxWithConstraints(Modifier.fillMaxSize().background(...).pointerInput(Unit) {})`

P&L / Positions has no blocker:

`PortfolioScreen.kt:77`
```kotlin
BoxWithConstraints(Modifier.fillMaxSize().background(Color(p.canvas))) {      // no pointerInput
```
`MainActivity.kt:276-283`
```kotlin
} else if (covered && page != "News") {
    if (!pnlPane) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .55f))
        .clickable(interactionSource = null, indication = null, onClick = closePage))   // invisible on cover
    val card = if (pnlPane) Modifier.padding(start = sidebar + gutter) else if (wide) ...dialog... else Modifier
    Box(card.fillMaxSize().background(Color(...))) {                                      // no pointerInput
        when (page) { "PnL", "Positions" -> ... PortfolioScreen(...) ...
```

**(b) Where taps fall through on P&L.**
- The P&L `LazyColumn` has no size modifier (`PortfolioScreen.kt:101`), so it is only as tall as its content.
- Its `scrollable` node covers only the list. Taps outside the list are not handled:
  - the title `Label` (`:87-88`) and the `Rule()` (`:91`)
  - for a short holdings list (Zhuo's fixture-sized portfolio on the 345 dp cover), everything below the footnote

On 持仓 the `LotTable` `LazyColumn` is `fillMaxHeight` (`LotTable.kt` @HEAD `:504-507`), so only the title row and rule leak there.

**(c) What a leaked tap does.**
- **Cover (compact):** `pnlPane == false`, so the full-screen card sits over the *invisible* scrim. The tap reaches `clickable(onClick = closePage)`, which sets `page = "Stocks"`, and Zhuo is back on the watchlist with live prices, or on the detail if `explicit` was set.
  - The scrim calls `closePage` directly. This **bypasses the unsaved-draft guard** (`PortfolioScreen.kt:65-70`).
  - `LotTable` is disposed, so unsaved draft rows are silently dropped. Inline edits are flushed by `onDispose`.
- **Inner (wide):** `pnlPane == true`, so there is no scrim. The card sits over the hidden `StockDetail` of the selected ticker (`MainActivity.kt:243-260`, same region `padding(start = sidebar + gutter)`).
  - The tap reaches the detail: `markRead` (`:247-255`) sets `explicit`/`opened` and selects the ticker.
  - Worse, any detail control under the finger fires:
    - range chips
    - chart scrub
    - PositionCard 编辑 / ⊕ (opens that stock's `SymbolLotsSheet` on top of P&L, i.e. "个股" pops up)
    - the watchlist pill (`StockDetail.kt:189-191`, removes the stock via `paneRemove`)

**(d) Why it correlates with live updates (likely, not proven).** Each refresh changes the layout under the finger:
- Default sort is `MARKET_VALUE` descending (`PnlTablePrefs.kt:53-54`). `sorted = state.pnlTable.sorted(rows)` (`PortfolioScreen.kt:74`) re-sorts on every quote.
- `busy && total.value == null` swaps text for `LoadingBar`s (`:129,135,138`, `AmountLabel` `:240-243`).
- The YTD retry button and the stale banner appear and disappear (`:102-104,165-171`).

So the list height and row positions change between the moment Zhuo aims and the moment the tap lands. A tap meant for a row or for the footnote lands on empty card space, falls through, and the page "jumps". From his side this looks like "the price update pulled me back".

### 1.5 Refresh-caused P&L scroll and row disruption (no navigation, but in the requirement)

- `items(sorted, key = { it.ticker.symbol })` (`PortfolioScreen.kt:160-162`) with live re-sort means rows reorder under the reader on every tick. When the first visible item is a row, LazyList keeps that *key* anchored, so the viewport follows it to its new index.
- The non-row items (`banner`, summary, holdings header, `stickyHeader`, footer; `:102-175`) have **no keys**. When the stale banner appears or disappears at index 0, everything shifts by one index.
- 编辑持仓 does not re-sort (`if (edit) rows`, `:74`) and its LazyColumn items are keyed (`"section"`, `lot-<id>` …), so it has no such problem.

### 1.6 Background updating today (already correct)

- Covered detail: `LocalQuotesVisible provides (page == "Stocks")` (`MainActivity.kt:259`). The hidden detail stops chart reloads (`StockDetail.kt:62-74,135-136`).
- Polling runs for `Stocks` / `PnL` / `searchDetail` (`MainActivity.kt:170`). It is off on `Positions`.
  - On 持仓 only the launch refresh and widget workers update the store. The edit table does not show live prices, so this is fine.
- No change is needed here. The fix only stops input leaking and stops re-sorting under the reader.

---

## 2. Reproducing on the emulator

Use the same harness as `PnlTableDeviceTest` (fixture `MarketApplication`, fake `MarketData`, `wm size`).

**Repro A: tap-through (deterministic, fails on current main).**
1. Set `wm size` for the cover (`345×840 dp`). Use the fixture's 6 holdings (NVDA, VOO, QQQ, AAPL, TSLA, AMD). Language zh or en.
2. Open 更多 → 盈亏. Wait for `pnlEditColumns`.
3. `ui.onRoot().performTouchInput { click(Offset(centerX, bottom - 24.dp)) }`, below the footnote, an area with no visible control.
   - **Current main:** the P&L title disappears and the watchlist header 股票/Stocks is shown.
   - **After the fix:** the page stays.
4. Same steps on 编辑持仓: tap the title text `持仓`/`Positions`. With a draft row open, the draft is lost without the discard dialog.
5. Inner (`1100×840`), P&L pane: tap the empty pane area over the detail's 编辑持仓 / range chips.
   - **Current main:** the detail reacts; a sheet opens or the range changes.
   - **After the fix:** nothing happens.

**Repro B: refreshes alone never navigate (guard test; passes on main and must keep passing).**
- Prices that change on each refresh: a `testSource` whose `sessionQuotes(…, liveOnly)` returns quotes multiplied by a counter for **both** `liveOnly` values. The current fixture returns `emptyMap()` for `liveOnly`, so the poll publishes nothing.
  - Alternate the multipliers so NVDA and VOO swap market-value order on each tick.
- Two ways to trigger:
  1. Call `runBlocking { app.refresh() }` N times. This is the same function the launch and widget paths use. It is fast.
  2. Run the real foreground poll. It needs an *advancing* clock, because `useReplay` fixes the clock and `ForegroundPoller` would then fetch only once (`ForegroundQuotes.kt:98-140`, cadence 10 s in `REGULAR`, `:10-16`). Set `app.clock = TickingClock(base = 2026-12-09T12:00 ET)` (base + `SystemClock.elapsedRealtime()` delta) and wait until `app.pollStatus.value.success` has advanced ≥ 2 times (≈ 25 s).
- No device-side clock change is needed.
- Run only on the emulator. These tests write the app's DataStore (they save and restore it, as the existing device tests do). **Never run them on Zhuo's phone.**

**Repro C: P&L row shuffle (fails on main).** Scroll P&L so that a row is the first visible item. Record each `pnlScrollRow_*` top. Run 2 refreshes that swap NVDA and VOO values. On main the row order and positions change.

---

## 3. Fix design

### F1 (required, the navigation fix): covered cards consume touches

`MainActivity.kt:281`, the single container for P&L, Positions, Settings and Search:
```kotlin
Box(card.fillMaxSize().background(Color(if (page == "Settings") p.grouped else p.canvas))
    .pointerInput(Unit) {}) {          // block pass-through to the scrim / hidden detail
```
- `pointerInput` is already imported in `MainActivity.kt:13`.
- Also add the same idiom to the `PortfolioScreen` root (`PortfolioScreen.kt:77`) so the screen is safe in any host (import `androidx.compose.ui.input.pointer.pointerInput`):
  ```kotlin
  BoxWithConstraints(Modifier.fillMaxSize().background(Color(p.canvas)).pointerInput(Unit) {}) {
  ```
- Effect:
  - The cover scrim is reachable only *outside* a card. A full-screen card has no outside, so P&L / 持仓 close only via ‹ 股票, ×, back or the discard dialog. All of these go through `requestClose`, so the draft guard holds.
  - On the inner dialog (Settings, Search), tapping outside the rounded card still closes it, as today.
  - On the inner P&L pane, nothing reaches the hidden detail.
- Children keep working: nested clickables, the LazyColumn scroll, the sticky-header resize/sort gestures and text fields sit *above* the blocker in the hit path. The empty `pointerInput` consumes nothing.

### F2 (required for "same scroll position"): stable keys for P&L non-row items

In `PortfolioScreen.kt:101-185`, give every non-row item a key in its own namespace (row keys are bare symbols):
```kotlin
item(key = "pnl:banner") {...}       item(key = "pnl:summary") / item(key = "pnl:empty") {...}
item(key = "pnl:holdingsHeader") {...}  stickyHeader(key = "pnl:tableHeader") {...}
item(key = "pnl:footer") {...}       item(key = "pnl:addFrom") {...}
```
- Also hoist `val pnlList = rememberLazyListState()` next to `scroll` (`:81`) and pass `state = pnlList`. This keeps the state explicit for the test. `rememberLazyListState` is saveable.
- Add `Modifier.fillMaxSize()` to this LazyColumn. Its scroll node then covers the whole page body, a second guard for F1.

### F3 (required for "same scroll position"; ordering policy confirmed by Zhuo, see Q1): freeze P&L row order while the page is open

- Rows keep updating their values live, but their order only changes on:
  - a sort change (header tap or column sheet)
  - the set of holdings changing
  - a row's sort value going null ↔ non-null (first load, quote lost)
  - the user's explicit refresh (pull or banner retry)
- Leaving and reopening the page re-sorts.

`PnlTablePrefs.kt` (pure, unit-testable):
```kotlin
internal fun PnlTablePrefs.orderKey(rows: List<Holding>): Any {
    val col = PnlColumn.byId.getValue(sortColumn)
    return listOf(sortColumn, sortAscending, rows.map { it.ticker.symbol }.toSet(),
        rows.filter { col.number(it) == null }.map { it.ticker.symbol }.toSet())
}
internal fun List<Holding>.inOrder(symbols: List<String>): List<Holding> {
    val bySymbol = associateBy { it.ticker.symbol }
    return symbols.mapNotNull(bySymbol::get) + filter { it.ticker.symbol !in symbols }
}
```
`PortfolioScreen.kt:74`:
```kotlin
var reorder by remember { mutableIntStateOf(0) }
val order = remember(state.pnlTable.orderKey(rows), reorder) { state.pnlTable.sorted(rows).map { it.ticker.symbol } }
val sorted = if (edit) rows else rows.inOrder(order)
```
- Bump `reorder++` from a wrapper around `refresh` used by the banner's retry (`:103`).
- `PnlColumn.number` / `byId` are already used by `sorted` (`PnlTablePrefs.kt:101-108`), so `PnlColumn.byId.getValue(sortColumn)` is safe after `normalized()`.

### F4 (no code change): what must NOT change

- Navigation model and every `rememberSaveable` in `MarketScreen`; BackHandler order (`MainActivity.kt:191-198`).
- Inner Settings / Search dialogs still close on an outside tap (scrim `:277-278` unchanged).
- Poll gating `watching` (`:170`), `LocalQuotesVisible` (`:259`), the poll / `checkSplits` trigger (`MarketApplication.kt:92`), launch refresh (`:108-122`), widget workers and intents.
- Edit-mode ordering on 持仓 (`if (edit) rows`) and all `LotTable` behaviour. **F1–F3 do not touch `LotTable.kt`.**
- Sort semantics in `PnlTablePrefs.sorted` and the header tap cycle (`PnlTablePrefs.kt:85-108`). F3 only decides *when* to re-apply them.
- Visuals: F1–F3 change no pixels. The screenshots must match round 8g / 8h except for live-value differences.

### Tests

**Unit (`tests/android/unit/PnlTableTest.kt`, append):**
- U1 `orderKey` is equal when only prices change (all non-null), and differs when the sort column or direction changes, a symbol is added or removed, or a row's sort value goes null ↔ non-null.
- U2 `inOrder` keeps the frozen order, drops symbols that are gone, and appends new symbols at the end.
- U3 frozen order plus `sorted`: after a price swap, `inOrder(oldOrder)` ≠ `sorted(newRows)`, so the freeze is observable. A reorder bump yields `sorted(newRows)`.

**Instrumented (new file `tests/android/instrumented/RefreshNavigationDeviceTest.kt`).**

Fixture: copy `PnlTableDeviceTest`'s `@Before` / `@After` (save and restore `store`, `clock`, `replay`, `testSource`, `lastLaunchRefresh`, `wm size reset`). Changes:
- `testSource.sessionQuotes` returns `quotes(tick)` for both `liveOnly` values, where `tick` is an `AtomicInteger` and the NVDA/VOO values swap market-value order on odd ticks.
- The clock is a `TickingClock` from `2026-12-09T12:00` ET for the poll variant.
- Use `app.store.position(k) { Position(...) }` as the P&L test does, or `addLot` (see §5).

Helper `refreshes(n)`: run `runBlocking { app.refresh() }` n times, then `ui.waitUntil(40_000) { app.pollStatus.value.success > s0 && ≥2 publishes }` (track `success` changes in a coroutine). Then `ui.waitForIdle()`.

For each viewport `cover=345` and `inner=1100`, × zh/en:
- **N1 `pnlStaysAndKeepsScrollAcrossRefreshes`:**
  - Open 盈亏 and scroll until the footer is visible (`performScrollToNode(hasText(footnote))`).
  - Record the `pnlScrollRow_*` top for each symbol and the first visible row.
  - Run `refreshes(3)`.
  - Assert: the P&L title exists; `pnlEditColumns` or the footnote is still displayed; on cover, the watchlist header `股票`/`Stocks` is not displayed; each row's top is unchanged within 1 px.
  - Assert the values *did* update: the NVDA market-value text changed. This proves the refresh happened in the background.
  - Fails on main because of the row shuffle; passes after F2 and F3.
- **N2 `pnlIgnoresTapsOnStaticAreas`** (fails on main on cover, passes after F1):
  - Open 盈亏 and click the title text, the bottom empty area (`bottom - 24.dp`) and the summary eyebrow.
  - After each click, assert the P&L title is still displayed.
  - On inner, also assert: `app.store.state.first().tickers` unchanged, no `SymbolLotsSheet` (`持仓 · ` title absent), and the detail range is unchanged (`ChartRange` chip `1D` selected).
- **N3 `editPositionsKeepsInputAcrossRefreshesAndTaps`:**
  - Open 更多 → 编辑持仓.
  - Click `lotCost_<NVDA lot id>` and replace the text with `123.4` without committing.
  - Add a draft row through `lotEntrySearch` → pick `AMD`. The draft row `lotDraft_*` exists.
  - Run `refreshes(3)`, then click the title `持仓`/`Positions`.
  - Assert: still on 持仓; `lotCost_<id>` text == `123.4` and still focused (`assertIsFocused()`); the draft row still exists; the LazyColumn's first visible item is unchanged.
  - Then press back. The discard dialog appears (`lot_discard_title`), which proves the draft guard was not bypassed. Choose keep.
- **N4 `detailLotsSheetSurvivesRefreshes`** (optional, cover only): open NVDA detail → 编辑, run `refreshes(3)`, assert the sheet title `持仓 · NVDA` is still displayed.
- **N5 `searchAndSettingsStillCloseOnOutsideTap`** (inner only, a regression guard for F1): open Settings and click the scrim outside the card. The page closes.

---

## 4. Screenshot plan

- Capture with `captureReleaseFrame` gated by `-e releaseShots yes` (same helper as `PnlTableDeviceTest.shot`). Write to `File(app.filesDir, "round8i-nav")`.
- Names: `nav-r8i-<page>-<state>-<viewport>-<lang>.png`, with viewport ∈ {cover, inner} and lang ∈ {zh, en}:
  - `nav-r8i-pnl-before-refresh-*`: P&L scrolled to the footer, before the refreshes.
  - `nav-r8i-pnl-after-refresh-*`: the same scroll and order after 3 refreshes, with new values. This is the key evidence.
  - `nav-r8i-pnl-after-tap-empty-*`: after N2's empty-area tap, P&L is still shown.
  - `nav-r8i-edit-after-refresh-*`: 编辑持仓 with `123.4` in the field, the focus underline and the draft row after the refreshes and the title tap.
  - optional `nav-r8i-detail-sheet-after-refresh-cover-*`.
- Copy to `~/market_viewer_notes/v0.1.9-splits/` and `docs/screenshots/v0.1.9-splits/`.
- Add a separate `docker/capture_release.sh` branch, `MARKET_CAPTURE_SUITES=round8i-nav`. It runs `RefreshNavigationDeviceTest#{pnlStaysAndKeepsScrollAcrossRefreshes,pnlIgnoresTapsOnStaticAreas,editPositionsKeepsInputAcrossRefreshesAndTaps}` and pulls `files/round8i-nav/*.png` to `/screenshots/v0.1.9-splits`. Copy the structure of agy's new `round8i` block; do not merge into it.
- Keep airplane mode, night mode and the overlay settings the same as `round8i`, so the frames match.
- Optional before/after evidence: run N2 on a build without F1 and save `nav-r8i-pnl-tap-empty-before-cover-zh.png` (it shows the watchlist).

---

## 5. Interactions with the concurrent split-handling change (agy)

agy's working-tree diff touches:
- `LotTable.kt`, `MarketApplication.kt`, `MarketStore.kt`, `Positions.kt`
- `LotTableDeviceTest.kt`, `PositionFlowTest.kt`, `LotsTest.kt`
- `docker/capture_release.sh`, docs

**This fix touches only:**
- `MainActivity.kt` (1 line, F1)
- `PortfolioScreen.kt` (F1 root, F2 keys and list state, F3 order)
- `PnlTablePrefs.kt` (F3 helpers)
- new `RefreshNavigationDeviceTest.kt`, `PnlTableTest.kt` (append), `capture_release.sh` (new suite branch)

There is **no source-file overlap** with agy's change. Sequencing:
1. Let agy finish, verify and commit round 8i first. Then apply this addendum on top as a separate commit, e.g. "Keep P&L and Positions in place during live refreshes". Do not edit while agy builds: both share the emulator and Gradle daemon.
2. `docker/capture_release.sh`: both add an `if [[ $suites == ... ]]` block near the top. Rebase this block after agy's commit; it is a textual neighbour, not a semantic conflict.
3. `MarketApplication.checkSplits` (agy changes `:233-238`) still runs at the start of every poll (`:92`). With N1/N3 on a ticking clock past `2026-12-09`, `checkSplits` may call `testSource.splits`. The test `MarketData` must use the interface default `splits = emptyList()` (do not delegate to live Yahoo). Otherwise a split adjustment would change lots during the test.
4. Lot fixtures: agy adds `Lot.basisDate` / `splitCutoff` (design summary) and edits the `position()` compat shim in `MarketStore.kt`. Write N3's fixture with `app.store.addLot(Lot(...))` using whatever constructor exists after agy's commit (set `basisDate` = the fixture date). Then no `checkSplits` work is due for those lots.
5. `LotTable.kt` (agy removes the immediate `checkSplits()` calls): no interaction. N3 relies only on the existing tags `lotCost_<id>`, `lotEntrySearch`, `lotDraft_<key>` and on `costEdits` / `rememberSaveable` drafts, which agy does not change.
6. `PositionFlowTest` (agy changes it): do not touch it.

## 6. Open questions for Zhuo

- **Q1 (F3):** freeze the P&L row order while the page is open, re-sorting only on a sort change, pull-to-refresh, holdings change or reopen? This is the default. Or keep live re-sorting and accept that rows move?
- **Q2:** confirm the repro. Was the jump right after touching or scrolling the page, especially the bottom area of 盈亏 on the cover, or the 盈亏 pane on the inner screen? If Zhuo is sure he did not touch anything, collect `adb logcat` / `dumpsys activity` from the *emulator* repro (not his phone) before shipping; no code path for that was found.

## Summary

- **Root cause.** Price refresh does not navigate; no refresh or poll code writes `page` / `explicit` / `searchDetail` (§1.2–1.3, all candidates checked with file:line). The jump comes from touch pass-through.
  - The P&L / 编辑持仓 card (`MainActivity.kt:281`, `PortfolioScreen.kt:77`) lacks the `pointerInput(Unit) {}` blocker that Settings, Search and the detail already have (`Overlays.kt:53,273`, `StockDetail.kt:163`).
  - On the cover, a tap or short drag on static or empty parts of the page reaches the invisible scrim → `closePage()` (`MainActivity.kt:277-278`). Zhuo lands back on 个股看盘, bypassing the unsaved-draft guard.
  - On the inner screen, it reaches the hidden 个股 detail (markRead, chips, 编辑持仓 sheet, even the watchlist pill).
  - Live updates make this likely: by default P&L re-sorts by market value on every tick, and loading placeholders change heights, so taps land on empty space.
- **Second issue.** P&L loses its scroll and row positions on every refresh: live re-sort with key anchoring, plus unkeyed banner and summary items.
- **Fix.**
  - F1: add `.pointerInput(Unit) {}` to the covered card and the PortfolioScreen root.
  - F2: stable keys, a hoisted list state and `fillMaxSize` for the P&L LazyColumn.
  - F3: freeze the P&L row order while open; re-sort on sort change, holdings or null-value change, explicit refresh or reopen. Pure helpers `orderKey` / `inOrder` in `PnlTablePrefs.kt`.
  - No changes to navigation state, poll gating, `LotTable` or the widgets.
- **Tests.**
  - Unit U1–U3 for `orderKey` / `inOrder`.
  - Instrumented `RefreshNavigationDeviceTest` N1–N5 (cover/inner × zh/en):
    - several `app.refresh()` calls plus real poll cycles with a ticking clock and price-swapping fake quotes
    - asserts the page, row positions, in-progress `123.4` input, focus and draft are kept
    - asserts taps on static areas do nothing, and the inner dialogs still close on an outside tap
  - N1 / N2 / N3 fail on current main.
- **Screenshots.** `nav-r8i-{pnl-before-refresh,pnl-after-refresh,pnl-after-tap-empty,edit-after-refresh}-{cover,inner}-{zh,en}.png` via a new `round8i-nav` capture suite, saved to `~/market_viewer_notes/v0.1.9-splits/` and `docs/screenshots/v0.1.9-splits/`.
- **Sequencing.** No source-file overlap with agy's split work (`MainActivity`, `PortfolioScreen` and `PnlTablePrefs` only). Land it after agy's round 8i commit. Add a separate capture-script branch. The test fake must keep `splits = emptyList()` and its lots must set `basisDate`. Run only on the emulator, never on Zhuo's phone.
- **Open questions.** Q1 (freeze order policy) and Q2 (confirm the touch before the jump).
