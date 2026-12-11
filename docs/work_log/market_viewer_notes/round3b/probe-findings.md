# Overnight feed and Android display findings

Sunday, Dec 6, 2026. All times are US Eastern (EST, UTC−05:00). Source revision `0113dbd`.

## A. Nasdaq chart lag during live trading

The three paired samples started 3 minutes 30 seconds and 4 minutes 1 second apart. At 22:17:01 the app used its Nasdaq fallback. The 22:17:32 retry repeated all requests and returned a Yahoo v7 quote. All requests represented in the table returned HTTP 200, as did the nine trade-list requests. The lag column subtracts the final chart minute from the Nasdaq last-sale minute. Nasdaq reports minutes. Yahoo reports seconds.

| Request start ET | Symbol | Chart points | First / last point ET | Chart `timeAsOf` ET | Nasdaq `/info` sale and time ET | Lag (min) | Yahoo overnight sale and time ET |
| --- | --- | ---: | --- | --- | --- | ---: | --- |
| 22:10:01 | NVDA | 1 | 21:00 / 21:00 | 22:09 | $137.12 at 22:09 | 69 | $137.17 at 22:09:54 |
| 22:10:01 | AAPL | 59 | 21:00 / 22:01 | 22:09 | $345.55 at 22:09 | 8 | $345.55 at 21:57:46 |
| 22:10:01 | VOO | 63 | 21:00 / 22:02 | 22:10 | $668.525 at 22:09 | 7 | $668.66 at 22:09:38 |
| 22:13:31 | NVDA | 1 | 21:00 / 21:00 | 22:12 | $136.90 at 22:13 | 73 | $136.91 at 22:13:28 |
| 22:13:31 | AAPL | 59 | 21:00 / 22:01 | 22:12 | $345.55 at 22:13 | 12 | $345.63 at 22:12:18 |
| 22:13:31 | VOO | 63 | 21:00 / 22:02 | 22:12 | $668.14 at 22:13 | 11 | $668.15 at 22:12:24 |
| 22:17:32 | NVDA | 1 | 21:00 / 21:00 | 22:17 | $137.40 at 22:17 | 77 | $137.40 at 22:17:31 |
| 22:17:32 | AAPL | 59 | 21:00 / 22:01 | 22:16 | $345.3155 at 22:17 | 16 | $345.63 at 22:12:18 |
| 22:17:32 | VOO | 63 | 21:00 / 22:02 | 22:16 | $668.56 at 22:17 | 15 | $668.35 at 22:15:20 |

The final chart point lagged the Nasdaq last sale in all nine comparisons. NVDA lagged by 69–77 minutes, AAPL by 8–16 minutes and VOO by 7–15 minutes.

Nasdaq reported rising volume for all three symbols from the first to the last sample. Rounded to whole shares, NVDA went from 3,197,130 to 3,269,353, AAPL went from 39,646 to 40,314, VOO went from 39,466 to 40,156.

At 22:10, NVDA’s chart headline showed $137.21 as of 22:09, but its only point was $138.04 at 21:00. At 22:12:40, the same default request returned 62 points through 22:01. At 22:14:49 it returned only the 21:00 point again. This establishes incomplete or stale chart responses while trades continued. It does not identify an internal caching mechanism or establish whether a trade occurred in every omitted minute.

The earlier 22:01 captures counted 3 NVDA points, 3 AAPL points and 62 VOO points. AAPL later returned 59 and VOO returned 63. VOO also lagged throughout the three samples. NVDA had the most reported volume and the largest observed gap. These measurements give no evidence that lower volume caused the gaps. [Original chart counts](../round3/shots/capture-charts.tsv)

Nasdaq describes a once-per-minute pull for its stock chart service. [Nasdaq chart FAQ](https://www.nasdaq.com/market-activity)

Host curl used the app’s browser user agent and requested `/api/quote/{symbol}/chart`, `/info` and `/realtime-trades` together. NVDA and AAPL used `assetclass=stocks`. VOO used `assetclass=etf`. The table counts `data.chart` and uses the point’s explicit ET label, `z.dateTime`. The app also interprets the numeric `x` as a wall-clock label. [Nasdaq chart](https://api.nasdaq.com/api/quote/NVDA/chart?assetclass=stocks) · [Nasdaq info](https://api.nasdaq.com/api/quote/NVDA/info?assetclass=stocks) · [SessionQuotes.kt:94](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/SessionQuotes.kt:94)

The existing API 35 capture test refreshed each Yahoo sample with its saved capture file removed. The app requested v7 with `overnightPrice=true`. All nine quotes identified their source as `BOATS Real Time Price`. The emulator logged v7 HTTP 200 at 22:10:03, 22:13:33, 22:17:34 ET, respectively. The table uses the overnight price and trade timestamp, independent of the Nasdaq venue. [ScreenshotCapture.kt:64](/home/zyin/dev/market_viewer/tests/android/instrumented/ScreenshotCapture.kt:64) · [Yahoo.kt:115](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/Yahoo.kt:115) · [SessionQuotes.kt:53](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/SessionQuotes.kt:53)

### Alternate requests

| Chart query | Observed result |
| --- | --- |
| `charttype=real` or `timeframe=1d` | At 22:11, both returned 62 NVDA points ending at 22:01. The default returned one at 21:00. By 22:12:40 the default also reached 22:01, while Nasdaq reported a 22:12 sale. At 22:14:49, both the default and real mode fell back to one point. The 1d variant still stopped at 22:01. At 22:16:43, real mode again reached 22:01 while NVDA info showed 22:16. AAPL and VOO showed no timing improvement. |
| `charttype=rs` | Nasdaq’s quote-page JavaScript uses this value for its 1D consolidated chart. All three requests returned HTTP 200 with null data and body error 1000. [Nasdaq’s published client](https://www.nasdaq.com/sites/acquia.prod/files/mercury-assets/v26.29.1/assets/api/api.CGnY-_gR.js) |
| `charttype=intraday`, `overnight`, or `gt` | All three symbols returned HTTP 200 with body status 400 and error 1011. |
| Other NVDA chart types | `pre` and `post` returned the single 21:00 point at 22:14. `gts`, `global` and `all` returned error 1011. |
| `markettype=overnight` or a time window | No consistently later endpoint. A requested 22:05–22:10 window still returned points starting at 21:00. |
| `fromdate` and `todate` | Dec 6 alone and Dec 6–7 returned no data, with body error 1000. |
| Missing or swapped `assetclass` | All returned HTTP 200 with body status 400. Missing class gave error 1007. The wrong class gave error 1001. |

`/realtime-trades` returned `rows=[]` and `totalRecords=0` in every main sample. Paging with `limit=20&offset=0` and adding a time filter also returned zero rows. Its `topTable` contained aggregate volume and reference prices. Those fields do not identify individual trades. [Nasdaq trade list](https://api.nasdaq.com/api/quote/NVDA/realtime-trades?assetclass=stocks)

## B. NVDA Open and the candle readout

The live screenshot shows Yahoo’s regular-session Open of $140.05. Both replay screenshots show $139.60 because replay disables session quotes and the chart fixture lacks that field. The four $133.63 values above the plot describe the final after-hours candle. [Live capture](../round3/shots/detail-1d-overnight-dark.png) · [Paused replay](../round3/shots/detail-paused-dark.png) · [Holiday replay](../round3/shots/detail-holiday-light.png)

| NVDA field | Live overnight screenshot | Paused and holiday screenshots |
| --- | --- | --- |
| Open | v7 `regularMarketOpen` = 140.05 | First valid regular five-minute bar opens at 139.59500122070312, displayed as 139.60 |
| Day High / Day Low | v7 `regularMarketDayHigh` / `regularMarketDayLow` = 141.18 / 136.51 | Chart metadata gives 141.18 / 136.51 |
| Regular close, in the large price header | v7 `regularMarketPrice` = 138.81 | Chart metadata `regularMarketPrice` = 138.81 |
| Prev Close | v7 `regularMarketPreviousClose` = 150.57 | Chart metadata `chartPreviousClose` = 150.57 |
| Volume | v7 `regularMarketVolume` = 345,830,899 (345.8M) | Chart metadata gives the same 345,830,899 (345.8M) |
| O / H / L / C above the 1D plot | Four dashes. The trading day has no Yahoo candles in this capture. | 133.63 / 133.63 / 133.63 / 133.63 |

The live capture calls `app.refresh()` and saves the parsed quotes. The v7 parser reads the regular price, previous close, open, high, low and volume. The refresh keeps those fields when it adds chart closes. The saved NVDA quote records 140.05 directly. The separate unit-test fixture also contains 140.05. [ScreenshotCapture.kt:305](/home/zyin/dev/market_viewer/tests/android/instrumented/ScreenshotCapture.kt:305) · [SessionQuotes.kt:50](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/SessionQuotes.kt:50) · [SessionQuotes.kt:66](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/SessionQuotes.kt:66) · [MarketApplication.kt:69](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/MarketApplication.kt:69) · [Original capture record](../round3/shots/round3-quotes.json) · [SessionQuotesTest.kt:12](/home/zyin/dev/market_viewer/tests/android/unit/SessionQuotesTest.kt:12)

Detail compares the direct and saved quotes by fetch time. A newer regular-market timestamp in chart history disqualifies the quote. Otherwise, each available regular quote field takes precedence over its chart counterpart. Prev Close follows the same preference. The statistics grid has no Close row. The large price header shows the regular close outside regular hours. The fixture’s final regular five-minute bar closed at 138.6300048828125. The header uses the 138.81 quote or metadata value. [StockDetail.kt:87](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/StockDetail.kt:87) · [StockDetail.kt:148](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/StockDetail.kt:148) · [StockDetail.kt:197](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/StockDetail.kt:197) · [StockDetail.kt:233](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/StockDetail.kt:233)

The harness sets the clock to Dec 7 at 20:30 or Jan 18 at 14:00 and clears saved quotes. Replay returns an empty session quote map and shifts the Dec 4 chart timestamps to the displayed session. It preserves prices. The paused screen uses the Dec 7 session. The holiday screen uses the last completed session, Friday Jan 15. The fixture has 193 observations and omits `meta.regularMarketOpen`. Its first bar at 04:00 opens at 143.17. Index 66, timestamp 1796394600, is the 09:30 bar. Its open supplies the fallback. The parser takes that open from the raw bars inside regular hours. If chart metadata also lacks the day high or low, it takes the maximum high or minimum low from those regular bars. The 15-minute display grouping does not determine that value. [ScreenshotCapture.kt:333](/home/zyin/dev/market_viewer/tests/android/instrumented/ScreenshotCapture.kt:333) · [MarketTestRunner.kt:17](/home/zyin/dev/market_viewer/tests/android/instrumented/MarketTestRunner.kt:17) · [MarketTestRunner.kt:28](/home/zyin/dev/market_viewer/tests/android/instrumented/MarketTestRunner.kt:28) · [nvda-dec4.json:1](/home/zyin/dev/market_viewer/tests/android/instrumented/assets/nvda-dec4.json:1) · [ChartHistory.kt:91](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/ChartHistory.kt:91) · [ChartHistory.kt:104](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/ChartHistory.kt:104) · [Models.kt:59](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/Models.kt:59)

For the 1D readout, the chart takes the last displayed candle inside the trading-day window and before or at the clock time. This includes after-hours candles. In the fixture, index 192 is a final singleton after the 15-minute grouping. Its Dec 4 timestamp is 1796432399 (19:59:59 ET), all four prices equal 133.63, and volume is zero. Replay preserves that candle in both screens. The live chart draws Nasdaq sale points separately. They supply no OHLC values. [ChartHistory.kt:77](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/ChartHistory.kt:77) · [ChartHistory.kt:28](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/ChartHistory.kt:28) · [DayChart.kt:29](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/DayChart.kt:29) · [DayChart.kt:105](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/DayChart.kt:105) · [Live chart counts](../round3/shots/capture-charts.tsv)

## C. Widget date and overnight percentages

The widget rendered “Dec 6” from the app clock at drawing time. It formats the instant as `MMM d` in the header market’s time zone, with New York as the fallback. The header chooses the first US listing when possible. Sunday at 22:02 ET was still Dec 6 in New York. The market schedule had already rolled to Monday’s Dec 7 trading date at 21:00. The adjacent “10:01 PM” uses the latest watchlist quote fetch time. [StockWidget.kt:112](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/StockWidget.kt:112) · [SessionDisplay.kt:83](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/SessionDisplay.kt:83) · [MarketApplication.kt:14](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/MarketApplication.kt:14) · [MarketSchedule.kt:86](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/MarketSchedule.kt:86) · [StockWidget.kt:49](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/StockWidget.kt:49) · [Capture times](../round3/shots/capture-times.tsv)

Both overnight percentage capsules use the regular close and previous regular close. For NVDA, 100 × (138.81 − 150.57) / 150.57 gives −7.81%. The list defaults to percent and toggles to the regular dollar change (−11.76) on tap. The moon identifies a valid overnight quote. The detail screen shows its change separately. The comparison of 137.68 versus 138.81 gives −0.81% in the original capture. [Models.kt:22](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/Models.kt:22) · [StockWidget.kt:172](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/StockWidget.kt:172) · [StockList.kt:40](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/StockList.kt:40) · [StockList.kt:75](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/StockList.kt:75) · [StockList.kt:192](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/StockList.kt:192) · [SessionDisplay.kt:112](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/SessionDisplay.kt:112)
