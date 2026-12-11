# Market Viewer 0.1.9

The Pixel 6 API 35 Docker emulator used America/New_York time. The app captures use dark mode and deterministic quotes, including the December 4 NVDA chart replay. Fold dimensions simulate window sizes on the Pixel emulator.

## Widgets

Each image shows Android rendering the app’s RemoteViews and list rows at the indicated size. Both builds use the same fixture, screen density, and corner radius. The before column uses the unmodified application at `f2eecf9`.

| Widget | Window | Size in dp | v0.1.8 | v0.1.9 |
| --- | --- | --- | --- | --- |
| 2x2 | Reference | 168 × 162 | [Before](before-widget-2x2-reference.png) | [After](widget-2x2-reference.png) |
| 2x4 | Reference | 336 × 162 | [Before](before-widget-2x4-reference.png) | [After](widget-2x4-reference.png) |
| 4x4 | Reference | 336 × 346 | [Before](before-widget-4x4-reference.png) | [After](widget-4x4-reference.png) |
| 2x2 | Cover | 132 × 140 | [Before](before-widget-2x2-cover.png) | [After](widget-2x2-cover.png) |
| 2x4 | Cover | 268 × 140 | [Before](before-widget-2x4-cover.png) | [After](widget-2x4-cover.png) |
| 4x4 | Cover | 268 × 292 | [Before](before-widget-4x4-cover.png) | [After](widget-4x4-cover.png) |
| 2x2 | Inner | 196 × 156 | [Before](before-widget-2x2-inner.png) | [After](widget-2x2-inner.png) |
| 2x4 | Inner | 396 × 156 | [Before](before-widget-2x4-inner.png) | [After](widget-2x4-inner.png) |
| 4x4 | Inner | 396 × 320 | [Before](before-widget-4x4-inner.png) | [After](widget-4x4-inner.png) |

Every size shows the session price beside the symbol when an extended trade is available. Below 155 dp, the small widget uses a tinted price and omits the glyph and sparkline. The 4×4 keeps the company name on the second line. The last visible row is whole. These choices follow the release requirements where the design allowed stacking or a partial row.

## App screens

| Screenshot | Visible result |
| --- | --- |
| [list-after-open.png](list-after-open.png) | Fresh quotes after launch, with the full watchlist visible. |
| [overflow.png](overflow.png) | P&L, Edit Watchlist, Edit Positions, and Settings. |
| [edit-all-positions.png](edit-all-positions.png) | Watched and off-watchlist holdings, plus an action to watch VOO again. |
| [pnl-empty.png](pnl-empty.png) | The empty portfolio offers positions from the watchlist. |
| [pnl-en.png](pnl-en.png) | English portfolio totals and per-holding gains. |
| [pnl-zh.png](pnl-zh.png) | Chinese portfolio totals and per-holding gains. |
| [pnl-two-pane.png](pnl-two-pane.png) | The holdings table occupies the right pane beside the watchlist. |
| [prior-day-chart.png](prior-day-chart.png) | The live mark of 140.04 is 0.89% above the Friday close of 138.81. |
| [two-pane-header-en.png](two-pane-header-en.png) | The 264 dp sidebar shows the clock and EST. |
| [two-pane-header-zh.png](two-pane-header-zh.png) | The 264 dp sidebar shows the clock and 美东时间. |
| [landscape-add-ime.png](landscape-add-ime.png) | The active keyboard sits below the full Save button. |
| [landscape-edit-ime.png](landscape-edit-ime.png) | Remove and Save stay above the active keyboard. |

## Market behavior

The app refreshes quotes on foreground entry. Starts within ten seconds share the latest full refresh. The yellow banner appears after a completed attempt when the newest watched quote is at least two hours old. A fresh quote hides the banner even when another ticker fails.

The 1D chart can page back five trading days. A normal US window starts at 9 PM Eastern the prior evening and ends at 8 PM. The exchange calendar supplies holidays and shortened sessions. The comparison uses the current eligible session price, or the regular price, against the selected day’s regular close.

P&L uses the same Today and Since Open calculations as stock detail. YTD uses cost for positions opened this year and the previous year’s final regular close for older positions. Missing year-end data leaves YTD unavailable. Portfolio percentages divide the sum of gains by the sum of their eligible USD baselines.

The old news tap raised `AndroidRuntimeException` in `CustomTabsIntent.launchUrl` at `BusinessNews.kt:117`. The localized context required a new task. The app now sends a browsable HTTP or HTTPS `ACTION_VIEW` intent. The list no longer fetches or opens news.

## Build and test results

The debug APK has version code 10 and is 12,860,861 bytes. Its SHA-256 is `87263445d8ae2a85e9c8cf193d89eca8813d0c9410d1e39da9bcee65c5a9dfb2`.

78 JVM tests and 34 connected tests passed. The separate idle and Chinese system-locale tests also passed. Android lint reported zero errors.

The keyboard tests cover Add and Edit with each numeric field focused. They measure both landscape sheet sizes and the wide dialog. Every tested action clears the keyboard by at least 8 dp.

| Idle screen | Frames | Sample time |
| --- | --- | --- |
| List | 0 | 8.000 s |
| Detail | 0 | 8.000 s |
| Pnl | 0 | 8.000 s |

The capture set contains 30 PNGs. The largest is 204,284 bytes.
