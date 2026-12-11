# Round 8l — Business News sheet: per-stock news (investigation + design)

Base: `a9cb935` (main == origin/main). Version stays 0.1.9 / versionCode 10. Source stays Yahoo.
Zhuo's request (Dec 11, 12:30 AM): 「先改这个」. It refers to Codex news report §四.4: "In the Business News sheet on the market page, tapping a stock only filters the 15 market-wide items. It does not fetch news for that company."
Paths are relative to `src/android/app/src/main/java/info/zhuoyin/marketviewer/` unless noted.

---

## 1. Root cause (verified at a9cb935)

| # | Where | What it does |
|---|---|---|
| 1 | `MainActivity.kt:273-280` | The sheet host. `LaunchedEffect(reload) { app.marketHeadlines(reload > 0) }`, then `NewsScreen(state, loading, { reload++ }, closePage)`. NewsScreen gets only `state`, `busy`, `refresh` and `close`. It has no handle to `app`, so it cannot fetch anything. |
| 2 | `BusinessNews.kt:88` | `val filters = listOf("All") + state.tickers.map { it.symbol }.filter { symbol -> state.snapshot.news.any { symbol in it.symbols } }`. A stock gets a chip **only if** one of the 15 market articles carries its tag. A watchlist stock with no market article has no chip. |
| 3 | `BusinessNews.kt:89` | `val filter = selected.takeIf { it in filters } ?: "All"`. If the selected chip disappears, the sheet falls back to All. |
| 4 | `BusinessNews.kt:90` | `val articles = state.snapshot.news.filter { filter == "All" \|\| filter in it.symbols }`. **This is the bug.** A stock chip is a tag filter over the market snapshot. No per-symbol request is made. |
| 5 | `BusinessNews.kt:96` | `if (filters.size > 1) Row(...)`. The chip row is hidden when no market article is tagged with a watchlist symbol. That happens on RSS fallback, on failure with an empty snapshot, and when no watchlist stock is in the news. |
| 6 | `MarketApplication.kt:33-43` | `marketHeadlines(refresh)` runs `yahoo.news()` and stores the result in `Snapshot.news` / `newsFetched` / `newsFailed`, with a 5-min reuse. |
| 7 | `MarketApplication.kt:24-31` | `symbolHeadlines(symbol, refresh)` uses `LruCache<String, Pair<Long, List<Article>>>(12)` and a 5-min TTL (`clock.millis() - cached.first in 0 until 300_000L`) under `newsLock`. It calls `yahoo.symbolNews(symbol)`. Only `DetailNews` uses it (`BusinessNews.kt:202`). An IOException propagates and is **not** cached, because `.also { put }` never runs. |
| 8 | `Yahoo.kt:265-272` | `news() = headlines("market","SPY",15)` and `symbolNews(symbol) = headlines(symbol, symbol, 10)`. On IOException, `headlines` falls back to the Yahoo RSS headline feed with `s=<rssSymbol>`. For a stock, the RSS fallback is therefore still **per symbol**. `MarketData.symbolNews` default = `news()` (`Yahoo.kt:83`). |
| 9 | `Yahoo.kt:58-67` | The JSON parser fills `Article.symbols` from `relatedTickers`. |
| 10 | `FallbackSources.kt:85-102`, esp. `:100` | The RSS parser builds `Article(title, link, source-or-"Yahoo Finance RSS", time, null)`. `symbols` keeps its default `emptyList()` (`Models.kt:28-29`). RSS results carry no tags. |
| 11 | `BusinessNews.kt:186-233` | `DetailNews` fetches on expand via `app.symbolHeadlines(symbol, force)`. It catches only `IOException`, then shows a failure row with Retry (`:215-217`), a 3-bar skeleton while `articles == null` (`:218-219`), `detail_news_empty` for an empty list (`:220`), and `take(8)` rows (`:221`). |

**Root cause.** The sheet has no per-symbol data path (rows 1 and 4). A stock chip only filters the market snapshot by tag. As a result:

- (a) The stock gets the intersection of its news with 15 generic items. Usually that is 0–2 items, and often the chip does not exist at all (row 2).
- (b) When market news came from the RSS fallback, every article has `symbols = []` (row 10). No chips are built, so stock news cannot be reached from the sheet at all.
- (c) The sheet and the detail page show different lists for the same stock.

---

## 2. Design

### 2.1 Decisions

1. **Chip list = "All" + every watchlist symbol, in watchlist order** (`state.tickers`, de-duplicated).
   - **Reason:** every stock can now be fetched on its own, so whether the market snapshot tags a stock no longer matters. Hiding a chip would hide news that exists. Watchlist order matches the list behind the sheet.
   - **Layout effect:** the row already uses `horizontalScroll` (`BusinessNews.kt:96`), so a long watchlist scrolls sideways. Nothing wraps or clips. The row is now visible whenever the watchlist is not empty, including RSS fallback and market failure. Before, the row was hidden in those cases, so the sheet is now 40 dp taller in them (28 dp chip + 12 dp bottom padding). With an empty watchlist, `filters == ["All"]` and the row stays hidden, as before.
   - **Selected symbol disappears:** keep `selected.takeIf { it in filters } ?: "All"`. The per-stock effect is keyed on the effective filter, so a fallback to All cancels any in-flight stock request. (The watchlist cannot normally change while the modal sheet is open. A store restore could change it, and this rule covers that case.)
   - **Name clash:** a ticker named `ALL` (Allstate) does not collide with the `"All"` sentinel, because the comparison is case-sensitive.
2. **Stock chip → `app.symbolHeadlines(symbol, refresh = false)`.** This is the same cache as the detail page, so both screens show the same items for 5 min. No tag filtering is applied to the result, so RSS results with no tags still display.
3. **Items shown: `take(8)`, through a shared constant `SymbolNewsShown = 8`** that both `DetailNews` and the sheet use.
   - **Reason:** the requirement is "same items as the detail page". The detail page shows `take(8)` of 10. Showing 10 in the sheet would make the two lists differ at rows 9–10. One constant keeps the two screens from drifting apart later.
4. **"All" is unchanged:** same source (`state.snapshot.news`), same banner (`news_unable_load` / `news_showing_saved` + Retry → `refresh`), same skeleton rule (`busy && news.isEmpty()`), same rows and symbol chips.
5. **Article rows:** use the same `ArticleRow(…, true, 76.dp, openArticle)` with the same symbol-chip lambda for both modes. Yahoo JSON per-symbol results usually carry `relatedTickers`, so they show chips (watchlist only, max 2). RSS rows show none. Clicking a row still goes through `articleOpener` → `openNews` (external browser, CATEGORY_BROWSABLE, snackbar + copy link when no browser).
6. **Re-tapping the active chip does nothing** (no forced refetch). A chip is a selector, and an accidental double tap should not spend a request.
   - **Fresh data:** reopening the sheet after 5 min refetches through the TTL. Pull-to-refresh on the detail page (`refresh = true`) updates the shared cache, and the sheet sees the new data.
   - **Retry** (failure only) re-runs the request with `refresh = false`. A failure is never cached, so this always reaches the network unless the detail page filled the cache in the meantime. Either way the result is correct.

### 2.2 State model for the selected stock

These states live in `NewsScreen` and are all reset by `remember(stock)`, where `stock = filter.takeIf { it != "All" }`:

| State | Representation | UI |
|---|---|---|
| Loading | `stockNews == null && !stockFailed` | 4-row skeleton (the existing sheet skeleton `BusinessNews.kt:114-123`) |
| Loaded | `stockNews` non-empty | `stockNews.take(8)` rows |
| Empty | `stockNews == []` | `detail_news_empty` ("No recent news for %1$s" / 「暂无 %1$s 相关新闻」), reused |
| Failed | `stockFailed` | Banner row: `news_unable_load` + `action_retry` (same strings as DetailNews) → `stockRetry++` |

- **Stale requests and fast switching.** The request runs in `LaunchedEffect(stock, stockRetry)`. When the user switches chips, Compose cancels the previous effect, and `remember(stock)` gives the new chip fresh state. The UI shows the new chip's skeleton at once, never the previous stock's list. A cancelled request cannot write state, because its coroutine is cancelled. It also cannot poison the cache:
  - A cancel while waiting on `newsLock` throws `CancellationException` from `Mutex.lock`.
  - A cancel during the blocking OkHttp call inside `withContext(Dispatchers.IO)` throws `CancellationException` when `withContext` resumes. The `.also { headlines.put }` step is skipped.
  - Catch **only** `java.io.IOException`, as DetailNews does. Never catch `Exception` or `Throwable`, because either would swallow cancellation.
- **Lock sharing.** `newsLock` is shared with `marketHeadlines`. If the user taps a stock while the market fetch is still running, the stock request waits for it. This is acceptable: the skeleton shows meanwhile, and the market fetch is bounded by OkHttp timeouts. The current OkHttp call cannot be cancelled once it has started, so a quick A→B switch can make B wait for A's request to finish. This is not a correctness problem, so no change is planned.
- **Closing the sheet** removes NewsScreen from composition and cancels everything. Selection resets to All on each open: `NewsScreen` sits inside `if (page == "News" && newsRequested)`, so its `rememberSaveable` state is dropped when it leaves composition, and `MainActivity.kt:184` closes the sheet on recreate.
- **Scroll position:** `val list = remember(filter) { LazyListState() }`. Each chip starts at the top. Today, All and a filtered list share one scroll state. A per-stock list of 8 rows could otherwise open scrolled past its end.

### 2.3 How NewsScreen reaches MarketApplication

Pass `app` explicitly, mirroring `DetailNews(app: MarketApplication, …)`: `NewsScreen(app, state, busy, refresh, close)`. MainActivity already has `val app = application as MarketApplication` (`MainActivity.kt:60`). No CompositionLocal and no ViewModel are needed.

### 2.4 Code changes (exact)

#### `BusinessNews.kt`

Add top-level helpers (above `NewsScreen`, after `openNews`):

```kotlin
/** Rows shown for one stock's own news, in the sheet and on the detail page (same cache, same items). */
internal const val SymbolNewsShown = 8

/** Sheet filter chips: "All" followed by every watchlist symbol, in watchlist order. */
internal fun newsFilters(tickers: List<Ticker>): List<String> = listOf("All") + tickers.map(Ticker::symbol).distinct()
```

`NewsScreen`, **before** (`:80-139`, relevant parts):

```kotlin
fun NewsScreen(state: MarketState, busy: Boolean, refresh: () -> Unit, close: () -> Unit) {
    ...
    var selected by rememberSaveable { mutableStateOf("All") }
    val filters = listOf("All") + state.tickers.map { it.symbol }.filter { symbol -> state.snapshot.news.any { symbol in it.symbols } }
    val filter = selected.takeIf { it in filters } ?: "All"
    val articles = state.snapshot.news.filter { filter == "All" || filter in it.symbols }
    ...
                        Box(Modifier.clip(CircleShape).background(Color(if (active) p.text else p.elevated)).clickable { selected = symbol }
                            .height(28.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
    ...
                HorizontalDivider(thickness = .5.dp, color = Color(p.divider))
                if (state.snapshot.newsFailed || (!busy && state.snapshot.news.isEmpty())) {
                    Row(...) { ...news_unable_load / news_showing_saved... TextButton(onClick = refresh) {...} }
                }
                LazyColumn(Modifier.weight(1f)) {
                    if (busy && state.snapshot.news.isEmpty()) items(4) { ...skeleton... }
                    items(articles, key = Article::link) { article ->
                        ArticleRow(article, Modifier, true, 76.dp, openArticle) { ...symbol chips... }
                        Rule()
                    }
                }
```

**After:**

```kotlin
fun NewsScreen(app: MarketApplication, state: MarketState, busy: Boolean, refresh: () -> Unit, close: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val snack = remember { SnackbarHostState() }
    val openArticle = articleOpener(snack)
    var selected by rememberSaveable { mutableStateOf("All") }
    val filters = newsFilters(state.tickers)
    val filter = selected.takeIf { it in filters } ?: "All"
    val stock = filter.takeIf { it != "All" }
    // The selected stock's own news, from the same per-symbol cache as DetailNews. Not re-filtered by tag:
    // RSS fallback results carry no symbols.
    var stockNews by remember(stock) { mutableStateOf<List<Article>?>(null) }
    var stockFailed by remember(stock) { mutableStateOf(false) }
    var stockRetry by remember(stock) { mutableIntStateOf(0) }
    LaunchedEffect(stock, stockRetry) {
        if (stock != null) {
            stockFailed = false
            try { stockNews = app.symbolHeadlines(stock, false) } catch (_: java.io.IOException) { stockFailed = true }
        }
    }
    val articles = if (stock == null) state.snapshot.news else stockNews.orEmpty().take(SymbolNewsShown)
    val skeleton = if (stock == null) busy && state.snapshot.news.isEmpty() else stockNews == null && !stockFailed
    val list = remember(filter) { LazyListState() }
    ModalBottomSheet(...unchanged...) {
        Box(...unchanged...) {
            Column {
                NewsHeader(...unchanged...)
                if (filters.size > 1) Row(...unchanged...) {
                    filters.forEach { symbol ->
                        val active = filter == symbol
                        Box(Modifier.testTag("newsChip-$symbol").clip(CircleShape).background(Color(if (active) p.text else p.elevated)).clickable { selected = symbol }
                            .height(28.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            ...unchanged Label...
                        }
                    }
                }
                HorizontalDivider(thickness = .5.dp, color = Color(p.divider))
                if (stock == null) {
                    if (state.snapshot.newsFailed || (!busy && state.snapshot.news.isEmpty())) {
                        ...unchanged market banner (refresh)...
                    }
                } else if (stockFailed) {
                    Row(Modifier.fillMaxWidth().testTag("newsSheetFailed"), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Label(ctx.getString(R.string.news_unable_load), 14, p.secondary)
                        TextButton(onClick = { stockRetry++ }) { Text(ctx.getString(R.string.action_retry)) }
                    }
                }
                LazyColumn(Modifier.weight(1f), state = list) {
                    if (skeleton) items(4) { ...unchanged skeleton row... }
                    if (stock != null && stockNews?.isEmpty() == true) item {
                        Label(ctx.getString(R.string.detail_news_empty, stock), 14, p.secondary,
                            Modifier.fillMaxWidth().testTag("newsSheetEmpty").padding(16.dp))
                    }
                    itemsIndexed(articles, key = { _, article -> article.link }) { index, article ->
                        ArticleRow(article, Modifier.testTag("newsSheetItem-$index"), true, 76.dp, openArticle) {
                            ...unchanged symbol-chip lambda (watchlist-filtered, take(2), quote % colour)...
                        }
                        Rule()
                    }
                }
                ...footer + SnackbarHost unchanged...
```

`LazyListState`, `itemsIndexed`, `mutableIntStateOf` and `testTag` are already covered by the existing imports `androidx.compose.foundation.lazy.*`, `androidx.compose.runtime.*` and `androidx.compose.ui.platform.testTag`. `Article` links are already unique within each list: both parsers use `distinctBy(link)`.

`DetailNews`, **before** (`:221`): `articles.orEmpty().take(8).forEachIndexed { index, article ->`
**After:** `articles.orEmpty().take(SymbolNewsShown).forEachIndexed { index, article ->`

#### `MainActivity.kt:280`

Before: `NewsScreen(state, loading, { reload++ }, closePage)`
After:  `NewsScreen(app, state, loading, { reload++ }, closePage)`

The `marketHeadlines` effect (`:274-279`) is unchanged, so All behaves exactly as before.

#### `MarketApplication.kt` (test seam, one line after `symbolHeadlines`)

```kotlin
/** Test seam: the per-symbol cache outlives Activities, and connected tests share one process. */
internal fun clearSymbolHeadlines() = headlines.evictAll()
```

This is needed because the fixture clock is fixed (`useReplay`), so cached entries never expire between tests. Without the seam, the new test's NVDA entry would make `Round8DeviceTest#bothNewsEntriesOpenOnDemandAndArticlesOpenInBrowser` see `symbolNewsCalls == 0` (it asserts 1) when the full suite runs in one process.

No other files change: no strings, no Yahoo / RSS code, no store, no widgets, no version.

---

## 3. Tests

### 3.1 Unit — `tests/android/unit/NewsSheetTest.kt`

- `newsFilters` returns `["All", "NVDA","AMD","VOO","QQQ","MSFT"]` for that watchlist, in order, including symbols that no market article mentions.
- Duplicate symbols are removed. An empty watchlist gives `["All"]`, so the row is hidden.
- `SymbolNewsShown == 8` (guards the detail/sheet equality contract).

### 3.2 Connected — `tests/android/instrumented/NewsSheetDeviceTest.kt` (after only)

**Fixture.** Base it on `Round8DeviceTest`'s `@Before`: `useReplay("2026-12-09T12:00")`, dark theme, Manual interval, and restore everything in `@After`.

- Watchlist: `NVDA, AMD, VOO, QQQ, MSFT`.
- Call `app.clearSymbolHeadlines()` in **both** `@Before` and `@After`.
- Fake `MarketData` records `symbolNewsCalls: MutableList<String>` and `newsCalls`.
- `news()` returns 4 market items:
  - M1 "Stocks drift ahead of Fed decision" `[]`
  - M2 "Chipmakers lift Nasdaq" `["NVDA"]`
  - M3 "Treasury yields edge lower" `[]`
  - M4 "Index funds draw record inflows" `["VOO"]`
- `symbolNews(s)`:
  - NVDA → 10 JSON-style items N1..N10 tagged `["NVDA"]`. N1 has the same link as M2, so the overlap is legitimate. N2..N10 do not appear in the market list.
  - AMD → 3 RSS-style items, `symbols = []`, publisher `"Yahoo Finance RSS"`.
  - QQQ → `emptyList()`.
  - VOO → the 1st call throws `IOException`, later calls return 2 items.
  - MSFT → `gate.await()` (a `CompletableDeferred<Unit>`), then 2 items.
- Images are `null`, because the device is in airplane mode.
- Seed the snapshot with `news = M1..M4, newsFetched = now`, so the sheet opens with no market fetch.

Open the sheet with `menu()` → `"Business News"` (as `Round8DeviceTest:311-312`).

| Test | Asserts |
|---|---|
| `allChipsShowWholeWatchlist` | `newsChip-NVDA/AMD/VOO/QQQ/MSFT` all exist. AMD, QQQ and MSFT have no market article. The chip order matches watchlist order (left bounds increase). `symbolNewsCalls` is empty (opening the sheet fetches nothing per symbol). |
| `stockChipFetchesThatStocksOwnNews` | Tap `newsChip-NVDA` → `symbolNewsCalls == ["NVDA"]`. `newsSheetItem-0..7` exist and show N1..N8 in order (`assert(hasText(title, substring = true))`, scrolled into view). `newsSheetItem-8` does not exist. M1 and M3 text do not exist. `newsCalls` is unchanged. |
| `sheetMatchesDetailPageForSameStock` | Tap NVDA, collect the titles of `newsSheetItem-0..7`, close the sheet. Open the NVDA detail (`contentDescription "NVDA,"`), expand `detailNewsToggle`, and check that the titles of `detailNewsItem-0..7` are equal in order. `symbolNewsCalls == ["NVDA"]`, a single call, which proves the shared cache. |
| `allIsUnchanged` | On open, `newsSheetItem-0..3` == M1..M4. Tap NVDA, then `newsChip-All` → M1..M4 again, and the NVDA chip shows under M2. Seed `newsFailed = true` → the All banner "Showing saved news" plus Retry shows. Tap Retry → `newsCalls` +1. Tap NVDA → the market banner is gone. |
| `untaggedRssResultsStillDisplay` | Tap AMD → 3 rows show with "Yahoo Finance RSS". There is no tag filter, and no symbol chips sit under the rows. |
| `emptyStateEnAndZh` | Tap QQQ → `newsSheetEmpty` has text "No recent news for QQQ". Switch to Chinese → 「暂无 QQQ 相关新闻」. |
| `failureThenRetry` | Tap VOO → `newsSheetFailed` shows "Unable to load Business News" and Retry. Tap Retry → 2 VOO rows show. `symbolNewsCalls == ["VOO","VOO"]`. |
| `fastSwitchKeepsLatestOnly` | Tap MSFT → the skeleton shows and no rows show. Tap NVDA before the gate is released → N1..N8 show. `gate.complete(Unit)` → still NVDA, no MSFT titles. Tap MSFT → a 2nd MSFT call is recorded, which proves the cancelled result was not cached. The fake's `await` is cancellable, so it releases `newsLock` when cancelled. |
| `sheetArticleOpensBrowser` | Tap an NVDA row. An `ActivityMonitor` (as in `Round8DeviceTest:286-299`) sees `ACTION_VIEW` with the row's link and `CATEGORY_BROWSABLE`. |

**Regression runs:**

- `Round8DeviceTest`. Its `symbolNews` asserts `"NVDA"`, but it never taps a sheet chip, so the assertion still holds. The chip row now appears in its sheet, which is harmless.
- `IdleRedrawTest`.
- `ArticleIntentTest`.

---

## 4. Screenshots

**Capture rules:**

- Emulator and fixture only. Airplane mode and dark theme, as in all release suites.
- No real holdings. `@After` restores the saved state, the same pattern as the other suites.

**Capture class:** `tests/android/instrumented/NewsSheetCapture.kt`, separate from the verification test.

- **Compiling against the base:** the class must compile at `a9cb935`. It uses no `clearSymbolHeadlines`, no new tags and no new signatures.
- **Finding chips:** it finds a chip as the node with text `"NVDA"` whose top lies within 4 px of the top of the `"All"`/`"全部"` chip. This tells the sheet chip apart from the watchlist row behind the sheet.
- **One process per method:** it runs **one method per `am instrument` call**, so every method starts with an empty cache.
- **Phase:** the phase comes from `-e newsPhase before|after`.
- **Data:** the fixture is the one from §3.2. The market items include M2 tagged NVDA, so the base sheet has an NVDA chip that shows 1 item. Per-symbol NVDA returns N1..N10, so the after sheet shows 8 different headlines. The difference is visible.

**Viewports** (dp, `wm size` as `PaneWidthDeviceTest.setViewport`):

- `cover` 345×840
- `inner-portrait` 840×1100
- `inner-landscape` 1100×840

The sheet is a `ModalBottomSheet` in every layout. On inner screens it is centered at M3's default maximum width.

**Names** (`news-sheet-<phase>-<viewport>-<view>-<lang>.png`):

- **Both phases:** `news-sheet-{before,after}-{cover,inner-portrait,inner-landscape}-{all,nvda}-{zh,en}.png` = 24 files.
  - "all" proves All is unchanged.
  - "nvda" shows 1 filtered item before and 8 own items after.
- **After only, cover:** `news-sheet-after-cover-{amd-rss,loading,empty,failed}-{zh,en}.png` = 8 files.
  - `amd-rss` shows a chip that did not exist before, with untagged RSS rows.
  - `loading` uses the MSFT gate.
  - `empty` uses QQQ.
  - `failed` uses VOO on its 1st call.
- **After only, inner portrait:** `news-sheet-after-inner-portrait-amd-rss-{zh,en}.png` = 2 files.
- **Before only:** `news-sheet-before-cover-chips-{zh,en}.png` = 2 files. They show that AMD, QQQ and MSFT have no chip.

Total: 36 files.

**Capture branch** — add to `docker/capture_release.sh`, same shape as `round8i-nav` (`:46-61`):

- Selection: `MARKET_CAPTURE_SUITES=news-sheet` or `news-sheet-before` (default suite `round8`, `capture_release.sh:4`).
- Setup: airplane mode on, `uimode night yes`, Pixel overlay disabled.
- Run: loop over the method names, calling `am instrument -w -e releaseShots yes -e newsPhase <phase> -e class $pkg.NewsSheetCapture#<method>` for each, and require `OK (`.
- Pull: copy `files/news-sheet/*.png` to `/screenshots/v0.1.9-news-sheet`.
- Run command: `MARKET_CAPTURE_SUITES=news-sheet ./build_android.sh screenshots`. It mounts `docs/screenshots` as `/screenshots` (`build_android.sh:34-37`, `entrypoint_android.sh:35`).

**Before shots:** create a throw-away `git worktree` at `a9cb935`, as round 8k did (`docs/design/round8k-pane-width.md` §5).

1. Copy only `NewsSheetCapture.kt` and the new capture branch into it, uncommitted.
2. Run `news-sheet-before`.
3. Delete the worktree.

**Output:** `docs/screenshots/v0.1.9-news-sheet/` (committed) and a copy in `~/market_viewer_notes/v0.1.9-news-sheet/shots/`.

---

## 5. Steps for agy (Gemini Neon) and commit plan

1. **Commit 1 — design doc.** Copy this file, trimmed, to `docs/design/round8l-news-sheet-symbol-news.md`. Message: `Add round 8l news-sheet per-stock news investigation and design`.
2. Implement §2.4 in `BusinessNews.kt`, `MainActivity.kt` and `MarketApplication.kt`. Nothing else changes: Yahoo / RSS, strings, widgets and the version stay as they are.
3. Add `NewsSheetTest.kt` (§3.1) and run `./build_android.sh verify`.
4. Add `NewsSheetDeviceTest.kt` (§3.2), `NewsSheetCapture.kt` and the capture branch (§4). Run `./build_android.sh instrumented-test` for `NewsSheetDeviceTest`, `Round8DeviceTest`, `IdleRedrawTest` and `ArticleIntentTest`. All must pass.
5. **Commit 2 — implementation.** Code, unit test, connected test, capture class and capture branch. Message: `Fetch the selected stock's own news in the Business News sheet`.
6. Capture the before shots (worktree at a9cb935) and the after shots (`MARKET_CAPTURE_SUITES=news-sheet ./build_android.sh screenshots`). Copy them to `~/market_viewer_notes/v0.1.9-news-sheet/shots/`.
7. **Commit 3 — evidence.**
   - Add `docs/screenshots/v0.1.9-news-sheet/*.png`.
   - Add a short evidence section to the design doc: the shot list, test output, and the `symbolNewsCalls` logs.
   - Message: `Add round 8l news-sheet verification evidence`.
8. No push. Keep 0.1.9 / versionCode 10. Leave the interactive agy pid 215925 alone.

---

## 6. Summary

- **Root cause:** the sheet (`BusinessNews.kt:88-90`) never fetches per stock. A stock chip tag-filters the 15 market items in `snapshot.news`. Chips exist only for symbols tagged in those items, and RSS items are never tagged (`FallbackSources.kt:100`), so on fallback there are no chips at all. `NewsScreen` gets no `app` (`MainActivity.kt:280`), so it cannot reach `symbolHeadlines` (`MarketApplication.kt:27-31`). `symbolHeadlines` already does per-symbol Yahoo fetches with a per-symbol RSS fallback (`Yahoo.kt:266-272`).
- **Chip list:** "All" plus every watchlist symbol, in watchlist order (`newsFilters`). The row is visible whenever the watchlist is not empty and scrolls horizontally. A missing selection falls back to All.
- **State:** `remember(stock)` holds `stockNews: List<Article>?` and `stockFailed`, and `stockRetry` triggers a new request. `LaunchedEffect(stock, stockRetry)` calls `app.symbolHeadlines(stock, false)` and catches only IOException. Cancellation on chip switch makes stale results impossible and is never cached.
  - States: loading (skeleton), loaded (`take(SymbolNewsShown = 8)`, shared with DetailNews), empty (`detail_news_empty`), failed (`news_unable_load` + Retry).
  - No tag re-filtering, so RSS results show. All is untouched. Re-tapping a chip does nothing. Each chip gets its own scroll state.
- **Tests:**
  - Unit: `newsFilters` and the shared limit.
  - Connected `NewsSheetDeviceTest`: per-symbol fetch recorded, own news shown, items equal the detail page with one call, All unchanged including its banner and Retry, RSS untagged rows, empty in en/zh, failure + Retry, fast-switch cancellation, browser open.
  - New test seam `clearSymbolHeadlines()`, needed so the suite does not break `Round8DeviceTest`.
- **Screenshots (36):**
  - `news-sheet-{before,after}-{cover,inner-portrait,inner-landscape}-{all,nvda}-{zh,en}`
  - `news-sheet-after-cover-{amd-rss,loading,empty,failed}-{zh,en}`
  - `news-sheet-after-inner-portrait-amd-rss-{zh,en}`
  - `news-sheet-before-cover-chips-{zh,en}`
  - Suites `MARKET_CAPTURE_SUITES=news-sheet` / `news-sheet-before`. Output to `docs/screenshots/v0.1.9-news-sheet/` and `~/market_viewer_notes/v0.1.9-news-sheet/shots/`.

---

## 7. Verification evidence

- **Commits:** design `a18a0f5`, implementation `4599fdf` (base `a9cb935`, version `0.1.9` / `versionCode 10`).
- **Deviation from §2.4:** updated existing caller `tests/android/instrumented/ArticleIntentTest.kt:24` to pass `it.application as MarketApplication` to the new `NewsScreen(app, ...)` signature.
- **Debug APK:** `dist/android/debug/market-viewer-0.1.9-debug.apk` — `13,137,494` bytes, SHA-256 `79b6f4fbf8e9d69837d75fdf7f356e95b3b05f716f3d8c0d0a21eaa70a77e890`.
- **Unit tests (`./build_android.sh verify`):** `177 / 177` passed (`0` failed, `0` skipped; includes 3 new `NewsSheetTest` tests).
- **Android Lint (`./build_android.sh verify`):** `0` errors, `84` warnings (unchanged from round 8k).
- **Connected tests (`./build_android.sh instrumented-test`, Pixel 6 API 35 Docker emulator):** `93 / 93` passed (`0` failed, `0` skipped; includes 9 new `NewsSheetDeviceTest` tests, plus `Round8DeviceTest`, `ArticleIntentTest`, etc.) + `3 / 3` separate instrumentation runs (Exact alarm access `1/1`, Idle redraw `1/1`, Chinese system locale `1/1`).
- **Idle redraw (`IdleRedrawTest#idleFrames`):** `0` frames across all 6 screens (`list` 8001 ms, `detail` 8000 ms, `detail-after-scrub` 8000 ms, `detail-expanded` 8000 ms, `pnl` 8000 ms, `positions` 8000 ms).
- **Screenshots:** `36` PNGs in `docs/screenshots/v0.1.9-news-sheet/` (`14` before captured in a throwaway worktree at `a9cb935`, `22` after captured on `4599fdf`), indexed in `docs/screenshots/v0.1.9-news-sheet/MANIFEST.md`.

### Recorded `symbolNewsCalls` logs (`NewsSheetDeviceTest`)

| Test method | `symbolNewsCalls` | `newsCalls` |
|---|---|---:|
| `allChipsShowWholeWatchlist` | `[]` | 0 |
| `stockChipFetchesThatStocksOwnNews` | `[NVDA]` | 0 |
| `sheetMatchesDetailPageForSameStock` | `[NVDA]` | 0 |
| `allIsUnchanged` | `[NVDA]` | 1 |
| `untaggedRssResultsStillDisplay` | `[AMD]` | 0 |
| `emptyStateEnAndZh` | `[QQQ]` | 0 |
| `failureThenRetry` | `[VOO, VOO]` | 0 |
| `fastSwitchKeepsLatestOnly` | `[MSFT, NVDA, MSFT]` | 0 |
| `sheetArticleOpensBrowser` | `[NVDA]` | 0 |
