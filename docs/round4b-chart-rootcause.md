# Why the 1D chart stays grey

The US 1D detail screen withholds Yahoo history until both Nasdaq chart requests finish. On a first open, Compose draws a grey loading bar throughout that wait. The app also withholds the first usable Nasdaq line while it waits for the second response.

On the API 35 emulator, live NVDA history reached the screen’s data loader 4.72–5.92 seconds before the first visible chart, across three opens. The emulator reproduced the reported sequence. The physical v0.1.4 run has no synchronized trace here, so its exact four- and ten-second marks remain unattributed.

## What controls the grey box

Line references below use commit `1ee89da`. Kotlin filenames are relative to `src/android/app/src/main/java/info/zhuoyin/marketviewer/`.

1. On entry, `displayed` starts empty and `loading` starts true. The chart effect restores any chart cached for the range, then calls Yahoo. A new detail has an empty cache. The header can already show a saved quote or an independent session quote. See `StockDetail.kt:38–64` and `StockDetail.kt:89–105`.
2. After Yahoo returns, `raw` holds parsed history only inside the coroutine. For every US 1D session, the coroutine awaits `lastSales` before assigning either the cache or `displayed`. This applies during regular trading too. The effect clears `loading` in `finally`. See `StockDetail.kt:64–84`.
3. `lastSales` calls the default Nasdaq chart, then calls the same host with `charttype=real`, even when the default supplies usable prints. It returns the series with the latest last print, then the larger count on a tie. I/O errors return an empty series. A rate-limit cooldown can short-circuit the next request. See `Yahoo.kt:108–135` and `SessionQuotes.kt:95–113`.
4. The UI tests for a usable `displayed` chart first. Without one, `loading` selects a 256 dp `LoadingBar`. It draws a rounded grey spacer with an optional shimmer. A cached US day chart stays visible during refresh because its branch wins even when `loading` is true. The 150 ms crossfade belongs to the other chart branch. See `StockDetail.kt:184–199` and `StockList.kt:231–245`.

The v0.1.4 commit `68c8e28` uses the same fetch sequence at `StockDetail.kt:58–84` and the same loading branch at `StockDetail.kt:182–196`. The only change to `DayChart.kt` between these revisions sets the Canvas height from the pane layout.

## Measurements before any fix

I installed the existing `dist/android/debug/market-viewer-0.1.5-debug.apk` in the Docker emulator image selected by `build_android.sh`. The APK SHA-256 starts with `f041d102a4aae00b`. The API 35 x86_64 Pixel 6 emulator used KVM, SwiftShader, 2200 × 1768 pixels and 320 dpi. The detail opened in the right pane. Android animations were off, as in the repository’s emulator tests.

A separate instrumentation APK timed the existing MainActivity and chart code. It selected NVDA and used manual refresh to isolate one detail request. Cold means the first activity launch in a fresh instrumentation process. Warm means reopening the activity in that process with a fresh detail cache. The emulator itself stayed booted.

“History ready” marks the return of parsed Yahoo history on the UI thread. “Sales done” marks the return of the combined Nasdaq result. Both use Android’s elapsed realtime clock. The probe took display screenshots at a target interval of 125 ms and recorded each capture’s start and end. The frame interval runs from the start of the last negative capture to the end of the first capture with chart pixels. The detector matched three session regions in the right pane. I also inspected the screenshots for the grey box, candles, overnight line, axes and caption.

### Live Yahoo and Nasdaq, December 7, 2026, around 1:14–1:15 a.m. ET

All timings are milliseconds. The last column is an upper bound from activity launch to the first chart screenshot.

| Open | Nasdaq prints | History ready → sales done | History ready → first chart | Sales done → first positive capture end | Launch → chart |
|---|---:|---:|---:|---:|---:|
| Cold, first process | 253 | 5,652 | 5,775–5,918 | 266 | 7,489 |
| Cold, repeat process | 255 | 4,613 | 4,724–4,868 | 255 | 6,493 |
| Warm reopen | 255 | 5,113 | 5,137–5,282 | 169 | 5,504 |
| Cold, Nasdaq chart connections blocked | 0 | 20,005 | 20,073–20,218 | 213 | 22,252 |

On the repeat cold run, the default response contained 254 eligible prints. The second response contained 255. On the warm reopen, both contained 255. The second request alone took 2,069 ms cold and 2,060 ms warm. During that time the first series was already usable.

Yahoo returned 65 rolled candles on each live open. On the repeat opens, zero belonged to the active overnight window. The live chart therefore showed a Nasdaq line. Blocking Nasdaq left the axes, session bands and empty-overnight caption visible after the timeout. The block routed only the two Nasdaq chart requests through a loopback proxy that accepted TCP but never answered HTTP CONNECT. Both calls logged `SocketTimeoutException`. Yahoo and the independent header request retained their normal network paths.

### Controlled 245-point runs

The replay supplied 245 synthetic five-minute Yahoo records to the production parser. It produced 82 candles for the displayed window. The successful Nasdaq replay supplied 245 distinct overnight prints to each production Nasdaq parser. The controlled market clock was December 4 at 5:45 p.m. ET. This setup makes the Yahoo candles visible even when Nasdaq fails.

| Nasdaq condition | Open | History ready → sales done (ms) | History ready → first chart (ms) | Worker finished parsing Yahoo → first positive capture end (ms) |
|---|---|---:|---:|---:|
| Immediate replay | Cold | 64 | 145–289 | 1,034 |
| Immediate replay | Warm 1 | 24 | 80–224 | 242 |
| Immediate replay | Warm 2 | 26 | 80–224 | 245 |
| 2,000 ms added to each response | Cold | 4,026 | 4,172–4,315 | 5,038 |
| 2,000 ms added to each response | Warm | 4,029 | 4,017–4,164 | 4,169 |
| Live Nasdaq, fixed Yahoo replay | Cold | 4,858 | 4,893–5,046 | 5,782 |
| Both Nasdaq chart connections blocked | Cold | 20,019 | 20,103–20,246 | 21,068 |

In each blocked run, the grey box persisted across both read timeouts. In the blocked replay, the first positive screenshot showed the 82 Yahoo candles. In a separate earlier pass with live Nasdaq and the same Yahoo replay, the first positive screenshot arrived by 4,070 ms.

Cold startup also affected the definition of “ready.” In the immediate replay, parsing finished on the worker 745 ms before the UI coroutine received the result. The warm gaps were 18 and 21 ms. These are measured scheduling gaps under the probe. The trace does not isolate their cause. They occur before the serial Nasdaq wait.

## Other candidate causes

- Yahoo fetches and parses history on `Dispatchers.IO`, including the public-chart fallback. Nasdaq also fetches and parses on IO. Yahoo can try a second Yahoo host or acquire a session. These happen before Yahoo history returns. The separate header effect does not gate successful history. A missing Yahoo day chart can trigger an awaited session-quote fallback for a candle-free chart. See `Yahoo.kt:83–105,131–146,166–170`, `ChartHistory.kt:42–46,52–109` and `StockDetail.kt:53–76`.
- The shared HTTP client uses a 5 s connect timeout, a 10 s read timeout and a 20 s whole-call limit. Automatic connection retry is off. The two Nasdaq requests each get their own timeout on the same host. The measured blocked case hit both 10 s read timeouts. See `MarketHttp.kt:45–59` and `Yahoo.kt:108–135`.
- Once Compose receives a US day chart, one Canvas draws session bands, candles, volume bars, the overnight line and axes. The caption sits directly below it. `BoxWithConstraints` chooses compact labels during layout. There is no asynchronous width gate, path-building job, blur, shadow or entry animation in this branch. The overnight line uses adjacent pairs. Text measurement applies to band names, not every print. See `DayChart.kt:35–53,75–139,170–205`.
- The display clock updates on minute boundaries. The loading effect uses range, request, trade date, session and eligible quote refresh timestamps as keys. Quote updates can restart it during automatic refresh. The delay reproduced with manual refresh, one history call per open and no session change. The Canvas first appeared within 266 ms of sales completion on all three live opens. See `SessionDisplay.kt:19–29` and `StockDetail.kt:45–61`.

The chart’s accessibility description counts visible candles and Nasdaq prints separately. An observation of “245 points” alone cannot identify which request finished. The normal HTTP debug line records response headers before body reading and parsing. The emulator timing used the parsed-result return instead. See `DayChart.kt:71–75`, `ChartHistory.kt:29–31` and `MarketHttp.kt:48–67`.

## Recommended fix

Publish the Yahoo day history to the range cache and `displayed` as soon as it returns. Retain cached overnight prints that still match the trade window. End the full-chart loading state at that point. Draw the session bands, axes, caption and any eligible candles on the next frame.

Load Nasdaq as a separate update scoped to the symbol, range and trade window. Publish the first usable default series immediately, then merge the real-series response with `bestSeries`. If Yahoo has no candles in the current overnight window, show the chart structure and a pending overnight caption. On timeout, keep the base chart and change the caption to its empty state. Ignore late results after changing the symbol or window.

For a regression test, hold each Nasdaq response independently. Assert that the Yahoo candles appear while the default response is pending. Release the default and assert that its line appears while the real response is pending. Block both requests and assert that the Yahoo chart stays visible. Include the overnight case with zero eligible Yahoo candles.
