# Round 8l Implementation Report — Business News Sheet Per-Stock News

- **Base:** `a9cb935` (`origin/main`)
- **Tip:** `0be19f5` (local `main` only; nothing pushed)
- **Version:** `0.1.9` (`versionCode = 10`, unchanged)
- **Source:** Yahoo Finance + per-symbol Yahoo RSS fallback (unchanged)

## 1. Root Cause

Previously, `NewsScreen` (`src/android/app/src/main/java/info/zhuoyin/marketviewer/BusinessNews.kt:82-90`) had no handle to `MarketApplication` (`MainActivity.kt:280`) and never fetched per-symbol news:

1. Its chip list (`filters`) included only watchlist symbols that happened to appear in `Article.symbols` among the 15 market-wide headlines in `state.snapshot.news`. Watchlist symbols absent from those 15 items had no chip at all, and on Yahoo RSS fallback (`FallbackSources.kt:100`, where `symbols` is always empty) the entire chip row disappeared.
2. Tapping a stock chip merely filtered `state.snapshot.news` by tag (`filter in it.symbols`), returning 0–2 generic market items instead of fetching the company's own headlines via `MarketApplication.symbolHeadlines(symbol, refresh)` (already used by `DetailNews` with a 5-minute `LruCache` and per-symbol RSS fallback in `Yahoo.kt:266-272`).

## 2. Changes Made

- **`src/android/app/src/main/java/info/zhuoyin/marketviewer/BusinessNews.kt`**
  - Added `internal const val SymbolNewsShown = 8` and `internal fun newsFilters(tickers: List<Ticker>): List<String>` (`"All"` followed by deduplicated watchlist symbols in watchlist order).
  - Updated `NewsScreen` to accept `app: MarketApplication`.
  - Replaced snapshot tag-filtering with per-symbol state keyed by `remember(stock)` (`stockNews`, `stockFailed`, `stockRetry`) and `LaunchedEffect(stock, stockRetry)` calling `app.symbolHeadlines(stock, false)` catching only `java.io.IOException` (preserving coroutine cancellation on fast chip switches).
  - Kept `"All"` completely unchanged (`state.snapshot.news`, existing market banner + `refresh`, existing skeleton rule, symbol chips, and external-browser open behavior).
  - For a selected stock: shows 4-row loading skeleton while `stockNews == null && !stockFailed`, `stockNews.take(SymbolNewsShown)` without tag re-filtering (so untagged RSS items display), `detail_news_empty` (`newsSheetEmpty`) on empty list, and `news_unable_load` + `action_retry` (`newsSheetFailed`) on failure.
  - Added per-filter `LazyListState` (`remember(filter)`) and test tags: `newsChip-<symbol>`, `newsSheetItem-<i>`, `newsSheetEmpty`, `newsSheetFailed`.
  - Updated `DetailNews` to use `SymbolNewsShown` (`8`) so both screens show the exact same 8 items from the shared cache.
- **`src/android/app/src/main/java/info/zhuoyin/marketviewer/MainActivity.kt`**
  - Passed `app` into `NewsScreen(app, state, loading, { reload++ }, closePage)`.
- **`src/android/app/src/main/java/info/zhuoyin/marketviewer/MarketApplication.kt`**
  - Added `internal fun clearSymbolHeadlines() = headlines.evictAll()` test seam so connected tests sharing a process do not pollute each other's fixed-clock cache entries (preserving `Round8DeviceTest`).
- **`tests/android/instrumented/ArticleIntentTest.kt`**
  - Updated existing `NewsScreen(...)` call at line 24 to pass `it.application as MarketApplication` (see §4 Deviations).
- **`tests/android/unit/NewsSheetTest.kt`**
  - Added 3 unit tests covering `newsFilters` ordering/completeness, deduplication + empty watchlist + `"ALL"` ticker non-collision, and `SymbolNewsShown == 8`.
- **`tests/android/instrumented/NewsSheetDeviceTest.kt`**
  - Added 9 connected tests covering all watchlist chips, per-symbol fetch + 8-item cap, sheet-vs-detail parity with 1 cached call, `"All"` unchanged (including market failure banner + Retry), untagged RSS items, en/zh empty state, failure + Retry, fast-switch cancellation without caching cancelled results, and external browser intent launch.
- **`tests/android/instrumented/NewsSheetCapture.kt`** & **`docker/capture_release.sh`**
  - Added `@CaptureOnly` capture class (compiles cleanly against base `a9cb935` with no new tags/signatures) and `MARKET_CAPTURE_SUITES=news-sheet` / `news-sheet-before` branch running one `am instrument` process per method.

## 3. Commits (Local `main` Only)

1. `a18a0f5` — `Add round 8l news-sheet per-stock news investigation and design` (`docs/design/round8l-news-sheet-symbol-news.md`)
2. `4599fdf` — `Fetch the selected stock's own news in the Business News sheet` (implementation, unit test, connected test, capture class, capture branch)
3. `0be19f5` — `Add round 8l news-sheet verification evidence` (36 PNGs + `MANIFEST.md` in `docs/screenshots/v0.1.9-news-sheet/`, §7 evidence in design doc)

## 4. Deviations from Design

1. **`tests/android/instrumented/ArticleIntentTest.kt:24` updated:** Design §2.4 stated no other files change, but `ArticleIntentTest.headlineClickDispatchesBrowsableIntent` invokes `NewsScreen(...)` directly and needed `it.application as MarketApplication` as the new first argument to compile.
2. **Pre-existing observations (left untouched to stay strictly within scope):**
   - In `zh` shots, `NewsHeader` displays English `"Business News"` / `"From Yahoo Finance"` (identical in both `before` and `after`) because `ModalBottomSheet`'s Dialog window resets `LocalContext.current` inside the sheet lambda, whereas `NewsScreen` reads `LocalContext.current` before entering `ModalBottomSheet`.
   - In `loading` shots, `animator_duration_scale = 0` causes pre-existing `LoadingBar` to draw its static base color (`0xff1c1c1e`), which matches dark `p.surface`; with animators enabled on a real device, the shimmer highlight (`0xff2c2c2e`) animates over the sheet surface.

## 5. Build, Verification & Test Results

- **Debug APK:** `dist/android/debug/market-viewer-0.1.9-debug.apk`
  - Size: `13,137,494` bytes
  - SHA-256: `79b6f4fbf8e9d69837d75fdf7f356e95b3b05f716f3d8c0d0a21eaa70a77e890`
- **Unit tests (`./build_android.sh verify`):** `177 / 177` passed (`0` failed, `0` skipped; includes `NewsSheetTest` `3 / 3`).
- **Android Lint (`./build_android.sh verify`):** `0` errors, `84` warnings (unchanged from round 8k).
- **Connected Android tests (`./build_android.sh instrumented-test`, Pixel 6 API 35 Docker emulator):**
  - Main suite: `93 / 93` passed (`0` failed, `0` skipped; includes `NewsSheetDeviceTest` `9 / 9`, `Round8DeviceTest`, `ArticleIntentTest`, `PaneWidthDeviceTest`, etc.).
  - Separate instrumentation suites: `3 / 3` passed (`ExactAlarmHintTest` `1/1`, `IdleRedrawTest` `1/1`, `SystemLanguageTest` `1/1`).
- **Idle redraw (`IdleRedrawTest#idleFrames`):** `0` frames rendered across all 6 screens:
  - `list`: `0` frames (`8001 ms`)
  - `detail`: `0` frames (`8000 ms`)
  - `detail-after-scrub`: `0` frames (`8000 ms`)
  - `detail-expanded`: `0` frames (`8000 ms`)
  - `pnl`: `0` frames (`8000 ms`)
  - `positions`: `0` frames (`8000 ms`)

## 6. Recorded `symbolNewsCalls` from `NewsSheetDeviceTest`

Captured directly from AGP per-test logcat (`build/android/app/outputs/androidTest-results/connected/debug/market(AVD) - 15/logcat-info.zhuoyin.marketviewer.NewsSheetDeviceTest-*.txt`):

| Test method | `symbolNewsCalls` | `newsCalls` |
|---|---|---:|
| `allChipsShowWholeWatchlist` | `[]` | `0` |
| `stockChipFetchesThatStocksOwnNews` | `[NVDA]` | `0` |
| `sheetMatchesDetailPageForSameStock` | `[NVDA]` | `0` |
| `allIsUnchanged` | `[NVDA]` | `1` |
| `untaggedRssResultsStillDisplay` | `[AMD]` | `0` |
| `emptyStateEnAndZh` | `[QQQ]` | `0` |
| `failureThenRetry` | `[VOO, VOO]` | `0` |
| `fastSwitchKeepsLatestOnly` | `[MSFT, NVDA, MSFT]` | `0` |
| `sheetArticleOpensBrowser` | `[NVDA]` | `0` |

## 7. Screenshots & Comparisons

- **36 capture PNGs + `MANIFEST.md`:** committed in `docs/screenshots/v0.1.9-news-sheet/` and copied to `~/market_viewer_notes/v0.1.9-news-sheet/shots/`.
  - `14` before shots (captured from throwaway worktree at `a9cb935`, removed immediately after): `{cover,inner-portrait,inner-landscape}-{all,nvda}-{zh,en}` (12) + `cover-chips-{zh,en}` (2).
  - `22` after shots (captured on `4599fdf`): `{cover,inner-portrait,inner-landscape}-{all,nvda}-{zh,en}` (12) + `cover-{amd-rss,loading,empty,failed}-{zh,en}` (8) + `inner-portrait-amd-rss-{zh,en}` (2).
- **6 side-by-side NVDA comparison PNGs (all `< 300 KB`, in `~/market_viewer_notes/v0.1.9-news-sheet/shots/`):**
  - `news-sheet-compare-cover-zh.png` (`224,250` bytes / `219.0 KB`)
  - `news-sheet-compare-cover-en.png` (`227,941` bytes / `222.6 KB`)
  - `news-sheet-compare-inner-portrait-zh.png` (`184,521` bytes / `180.2 KB`)
  - `news-sheet-compare-inner-portrait-en.png` (`186,266` bytes / `181.9 KB`)
  - `news-sheet-compare-inner-landscape-zh.png` (`177,142` bytes / `173.0 KB`)
  - `news-sheet-compare-inner-landscape-en.png` (`179,156` bytes / `175.0 KB`)
