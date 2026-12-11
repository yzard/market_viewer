# Live U.S. overnight market data on December 6, 2026

Yahoo returned timestamped Blue Ocean ATS prices for all five symbols in one request with `overnightPrice=true`. Between 21:21:01 and 21:37:01 ET, all five prices moved. NVDA fell from $138.06 to $137.18. Nasdaq also returned overnight last sales for all five. Yahoo’s intraday candles stopped on Friday. TradingView’s public NVDA chart delivered five-minute Blue Ocean candles on Sunday. None of the successful probes identified its price as the consolidated U.S. tape.

All observation and trade times below use New York time (EST, UTC−05:00). Observation time means response receipt. Friday was December 4 and Sunday was December 6. All prices are USD.

A Securities Information Processor (SIP) combines trades across venues. The UTP plan defines the new overnight session as Sunday 21:00 to Monday 04:00 for this observation. Blue Ocean is an alternative trading system with its own overnight session starting at 20:00. [UTP session and fee notice](https://www.nasdaqtrader.com/TraderNews.aspx?id=UTP2026-33) · [Blue Ocean session](https://www.tradingview.com/blog/en/blue-ocean-ats-data-on-tradingview-53016/)

## Endpoint observations

The host probes used a browser-compatible HTTP client without an account or API key. Yahoo quote requests used its anonymous session and crumb. Paths beginning with `/v` use `query1.finance.yahoo.com`. At 21:21:01 ET, the Yahoo session bootstrap returned HTTP 404 at fc.yahoo.com and HTTP 200 at /v1/test/getcrumb. The app baseline used the APK’s own OkHttp client.

| Endpoint | HTTP | Overnight data? | Fields or request | Observed values | Observed ET |
| --- | --- | --- | --- | --- | --- |
| Yahoo `/v7/finance/quote?symbols=…` | 200 | No | `marketState, regularMarketPrice, postMarketPrice` | All five CLOSED. NVDA 138.81 regular, 133.63 post. | 21:19:46 |
| Yahoo v7, same batch plus `overnightPrice=true` | 200 | Yes, Blue Ocean | `marketState, quoteSourceName, overnightMarket{Price,Time,Change,ChangePercent}` | All five OVERNIGHT. NVDA 138.06 at 21:20:59. | 21:21:01 |
| Yahoo v7 overnight batch, repeat | 200 | Yes | Same five symbols and fields | NVDA 137.18 at 21:36:59. | 21:37:01 |
| Yahoo `/v10/finance/quoteSummary/NVDA?modules=price` | 200 | No | `price.marketState, preMarketPrice, postMarketPrice.raw` | CLOSED, empty pre-market price, post-market 133.63. | 21:19:56 |
| Yahoo v10, same module plus `overnightPrice=true` | 200 | Yes, Blue Ocean | `price.overnightMarketSource, overnightMarketPrice.raw, overnightMarketTime` | BOATS Real Time Price, 138.06, 1796610059. | 21:21:03 |
| Yahoo `finance.yahoo.com/quote/NVDA/` | 200 | Yes | Quote header and embedded v7/v10 JSON | 138.29, −0.52 (−0.37%), Overnight 21:19:39. | 21:19:58 |
| Yahoo `/v8/finance/chart/{symbol}` | 200 | No Sunday bars | `timestamp[], indicators.quote[0], meta` | Friday is the latest bar in every series. See chart table. | 21:19:48–21:26:16¹ |
| Yahoo `/v7/finance/spark`, NVDA 24h/5m inside quote page | 200 embedded | No Sunday points | `spark.result[0].response[0].timestamp, indicators.quote[0].close` | 193 points, last Friday 19:59:59. Metadata showed fulldayPrice 138.19. | 21:19:58 |
| Google `www.google.com/finance/quote/NVDA:NASDAQ?hl=en` | 200 | Yes | Overnight row and embedded quote tuple | 138.00, −0.81 (−0.58%), trade 21:18:31. | 21:19:58 |
| Google `www.google.com/finance/quote/VOO:NYSEARCA?hl=en` | 200 | Yes | Overnight row and embedded quote tuple | 669.37, 0.00 (0.00%), trade 21:15:41. | 21:19:58 |
| Nasdaq `api.nasdaq.com/api/quote/{symbol}/info?assetclass=…` | 200 | Yes, Nasdaq last sale | `marketStatus, primaryData.{lastSalePrice,lastTradeTimestamp,isRealTime}` | All five Global Trading Session. NVDA $138.28 at 21:19. See symbol table. | 21:19:58–21:25:11¹ |
| Nasdaq `/api/quote/{symbol}/chart`, same asset class | 200 | Yes, line points | `data.chart[].{x,y,z.dateTime}, timeAsOf` | NVDA 136.05, 137.09, 137.20 at 21:00–21:02. VOO 666.85 at 21:00. | 21:20:38 / 21:22:02 |
| Nasdaq `/api/quote/NVDA/realtime-trades?assetclass=stocks&limit=5` | 200 | No trade rows | `data.totalRecords, rows, topTable` | 0, empty rows. The summary reported NLS Plus volume. | 21:20:39 |
| TradingView `/chart/?symbol=BOATS%3ANVDA&interval=5` | 200 / 101 | Yes, five-minute candles | Browser chart series, time/open/high/low/close/volume | Five Sunday bars starting 21:00. The 21:20 bar was in progress. | 21:24:14 |
| Robinhood `api.robinhood.com/marketdata/historicals/NVDA/` | 200 | Only placeholders on Sunday | `interval=5minute&span=day`, bounds below | 24_7 returned 288 interpolated bars, all volume 0. Other bounds ended Friday. | 21:22:02 / 21:24:23 / 21:25:35 |
| Cboe `www.cboe.com/json/bzx/book/NVDA` | 403 | Unavailable | Public BZX book route | HTTP rejection. No conclusion about Cboe feed availability. | 21:22:02 |
| Alpaca `data.alpaca.markets/v2/stocks/bars?symbols=NVDA&timeframe=1Min&feed=sip` | 401 | Unavailable without credentials | `feed=sip`, start Sunday 21:00 | Explicit consolidated feed request returned no bars. | 21:23:41 |
| Nasdaq NVDA info, repeat | 200 | Yes | Same endpoint and fields | $137.1635, Dec 6, 2026 9:36 PM ET. | 21:37:01 |

¹ Individual receipt times appear below. HTTP 101 marks the browser’s upgrade to a WebSocket connection.

## Yahoo quote fields and repeat

The direct v7 request used `GET /v7/finance/quote?symbols=NVDA,AAPL,VOO,IBKR,SPCX&overnightPrice=true` plus the session crumb. It needed no field list. Yahoo returned `quoteResponse.result[]`. Each row identified its own symbol and `quoteSourceName="BOATS Real Time Price"`.

The default batch at 21:19:46 supplied the following Friday values. Pairs show the price and its provider timestamp, or the dollar and percentage change. All five rows omitted `preMarket*` and `overnightMarket*` fields.

| Symbol | Regular price @ ET | Regular change / % | Post price @ ET | Post change / % | fulldayPrice | fulldayChange / % |
| --- | --- | --- | --- | --- | --- | --- |
| NVDA | 138.81 @ 16:00:01 | -11.76 / -7.81% | 133.63 @ 19:59:59 | -5.18 / -3.73% | 138.81 | -16.94 / -11.25% |
| AAPL | 345.87 @ 16:00:01 | -0.98 / -0.28% | 344.94 @ 19:58:20 | -0.93 / -0.27% | 345.87 | -1.91 / -0.55% |
| VOO | 669.37 @ 16:00:00 | -10.11 / -1.49% | 665.21 @ 19:59:36 | -4.16 / -0.62% | 669.37 | -13.94 / -2.05% |
| IBKR | 75.04 @ 16:00:01 | -2.11 / -2.73% | 74.45 @ 19:23:36 | -0.59 / -0.79% | 75.04 | -2.70 / -3.50% |
| SPCX | 132.01 @ 16:00:01 | -6.73 / -4.85% | 130.75 @ 19:59:50 | -1.26 / -0.95% | 132.01 | -7.99 / -5.76% |

All five rows reported `exchangeTimezoneName="America/New_York"`, `exchangeTimezoneShortName="EST"` and `gmtOffSetMilliseconds=-18000000`. Four reported `exchange="NMS"`. VOO reported `PCX` for NYSE Arca. NVDA had `regularMarketPreviousClose=150.57`, `regularMarketOpen=140.05`, `regularMarketDayLow=136.51`, `regularMarketDayHigh=141.18` and `regularMarketVolume=345830899`. Its regular/post Unix times were 1796418001 and 1796432399.

All five Yahoo prices changed and all five trade times advanced in 16 minutes. NVDA’s second trade was two seconds old at receipt. IBKR’s was 8 minutes 37 seconds old.

| Symbol | Overnight @ 21:21:01 receipt | Change / % vs regular close | Trade ET (Unix seconds) | Overnight @ 21:37:01 receipt | Change / % vs regular close | Trade ET (Unix seconds) | Price moved |
| --- | --- | --- | --- | --- | --- | --- | --- |
| NVDA | 138.06 | -0.75 / -0.54% | 21:20:59 (1796610059) | 137.18 | -1.63 / -1.17% | 21:36:59 (1796611019) | Yes |
| AAPL | 345.90 | +0.03 / +0.01% | 21:20:37 (1796610037) | 345.51 | -0.36 / -0.10% | 21:33:10 (1796610790) | Yes |
| VOO | 669.08 | -0.29 / -0.04% | 21:20:38 (1796610038) | 668.17 | -1.20 / -0.18% | 21:34:37 (1796610877) | Yes |
| IBKR | 74.56 | -0.48 / -0.64% | 21:03:46 (1796609026) | 74.99 | -0.05 / -0.07% | 21:28:24 (1796610504) | Yes |
| SPCX | 132.90 | +0.89 / +0.67% | 21:20:56 (1796610056) | 132.01 | +0.00 / +0.00% | 21:36:59 (1796611019) | Yes |

In the opted-in batch, `fulldayPrice` equaled the overnight price for each symbol. At 21:21:01 the `fulldayChange` and `fulldayChangePercent` fields still matched the default response. For NVDA, Yahoo paired 138.06 with −16.94 and −11.25%, while its overnight change was −0.75 and −0.54%. Use the overnight fields together. The opted-in v7 rows omitted `postMarket*`. The opted-in v10 price module retained Friday’s post-market fields.

The quote page included the overnight price in its initial HTML. A `script[data-sveltekit-fetched][data-url]` entry identified the v7 quote request with `formatted=true` and `overnightPrice=true`. Its decoded JSON body contained `overnightMarketPrice.raw=138.29`, `overnightMarketChange.raw=-0.5200043`, `overnightMarketChangePercent.raw=-0.37461588` and `overnightMarketTime.raw=1796609979`. The visible header matched all four values. The page named Blue Ocean ATS. A separate embedded v10 response also carried overnight data. The initial price was available before a streaming connection. [Yahoo NVDA quote page](https://finance.yahoo.com/quote/NVDA/)

The direct v10 response named `overnightMarketSource="BOATS Real Time Price"`. Its raw percentage used a fraction (−0.0054030693), while direct v7 returned percentage points (−0.5403069). Both displayed −0.54%. The v7 rows kept `sourceInterval=15` and `exchangeDataDelayedBy=15` for Nasdaq listings and 0 for VOO. The actual trade timestamp gives the age of each observation.

## Intraday chart evidence

Every Yahoo v8 request used `includePrePost=true`. The first six responses used the anonymous Yahoo session. Follow-up chart requests also succeeded without a crumb. The NVDA 1d/5m request additionally set `overnightPrice=true&includeOvernight=true`.

| Symbol | Range / interval | Timestamps | Latest ET (Friday) | Last close | After Fri 20:00 / from Sun 21:00 | Observed ET |
| --- | --- | --- | --- | --- | --- | --- |
| NVDA | 1d/1m | 961 | 19:59:59 | 133.63 | 0 / 0 | 21:19:48 |
| NVDA | 5d/5m | 913 | 19:59:59 | 133.63 | 0 / 0 | 21:19:50 |
| NVDA | 1d/5m | 193 | 19:59:59 | 133.63 | 0 / 0 | 21:22:30 |
| NVDA | 5d/1m | 4801 | 19:59:59 | 133.63 | 0 / 0 | 21:22:32 |
| AAPL | 1d/1m | 825 | 19:58:20 | 344.94 | 0 / 0 | 21:19:51 |
| AAPL | 5d/5m | 907 | 19:58:20 | 344.94 | 0 / 0 | 21:26:10 |
| VOO | 1d/1m | 746 | 19:59:36 | 665.21 | 0 / 0 | 21:26:07 |
| VOO | 5d/5m | 876 | 19:59:36 | 665.21 | 0 / 0 | 21:19:53 |
| IBKR | 1d/1m | 431 | 19:23:36 | 74.45 | 0 / 0 | 21:19:54 |
| IBKR | 5d/5m | 525 | 19:23:36 | 74.45 | 0 / 0 | 21:26:13 |
| SPCX | 1d/1m | 947 | 19:59:50 | 130.75 | 0 / 0 | 21:19:56 |
| SPCX | 5d/5m | 913 | 19:59:50 | 130.75 | 0 / 0 | 21:26:16 |

Both `meta.currentTradingPeriod` and `meta.tradingPeriods` had only `pre`, `regular` and `post`. The NVDA 1d response put Friday’s boundaries at 04:00, 09:30, 16:00 and 20:00 ET. Its raw period boundaries were 1796374800, 1796394600, 1796418000 and 1796432400. Its final timestamp was 1796432399. Its final 1m candle had 133.63 for all four prices and zero volume. Its `meta.fulldayPrice` was 138.26 while `regularMarketPrice` was 138.81. The newer metadata price had no corresponding Sunday candle.

Nasdaq supplied minute line points for NVDA and VOO. For NVDA, `timeAsOf` was 21:20, but the last point was labeled 21:02. The first point had `z.dateTime="9:00 PM ET"`, `x=1796590800000` and `y=136.05`. That number interpreted as Unix milliseconds converts to 16:00 EST. The text and number differ by five hours. The arrays had one price per point, with no open, high, low or close fields. The response also repeated those prices in `volumeChart`.

TradingView delivered actual open, high, low, close and volume values in a signed-out browser. Its chart resolved `BOATS:NVDA` to `BOATS_LS:NVDA`, interval 5. At 21:24:14 the completed 21:00 bar was `[1796608800, 137.99, 138.34, 137.20, 138.29, 38643]`. The completed 21:15 bar was `[1796609700, 138.07, 138.32, 137.91, 138.30, 24032]`. These candles represent Blue Ocean trades. Two HTTPS scanner lookups returned 404 at 21:23:06 and 21:24:23. TradingView documents overnight charts and offers no public market-data API for this purpose. [NVDA chart](https://www.tradingview.com/chart/?symbol=BOATS%3ANVDA&interval=5) · [Overnight charts](https://www.tradingview.com/blog/en/overnight-session-59441/) · [API availability](https://www.tradingview.com/support/solutions/43000474413-i-need-access-to-your-api-in-order-to-get-data-or-indicator-values/) · [Data terms](https://www.tradingview.com/policies/)

Robinhood’s `bounds=24_7` response carried Friday’s 133.63 forward, including Sunday 21:00–21:15. Every returned bar had `interpolated=true` and `volume=0`. With `bounds=trading`, the last bar started Friday 17:55. With `bounds=hyper_trading`, the last bar started Friday 19:55.

## Google Finance quote parsing and reuse

Both English pages showed an explicit Overnight row beside the regular close. NVDA showed 138.00 at 21:18 and VOO showed 669.37 at 21:15. The embedded one-minute chart series for both ended Friday at 20:00. The overnight quote and chart have different timestamps. [NVDA](https://www.google.com/finance/quote/NVDA:NASDAQ?hl=en) · [VOO](https://www.google.com/finance/quote/VOO:NYSEARCA?hl=en)

The following slots are zero-based. For this page version, parse the JSON array in `AF_initDataCallback` without executing the script. Find the instrument record whose slot 1 matches both symbol and exchange. Slot 12 held the time zone. Slot 16 held price, dollar change and percentage points in its first three positions. Slot 18 held the extended trade time in Unix seconds at index 0. Slot 17 held the regular trade time. For NVDA the extended values were `[138,-0.80999756,-0.5835297]` and `1796609911`. For VOO they were `[669.37,0,0]` and `1796609741`.

Match the values and trade minute against the visible Overnight row for that instrument. If the tuple changes, locate the smallest enclosing row containing the Overnight label, price, change and time. Reject an ambiguous row. Both pages duplicated the quote record under numbered callback keys. Neither HTML document had a `data-last-price` attribute. Google served both pages without a key. Its terms require prior written consent for copying, storing, reprocessing or redistributing the data. [Google Finance disclaimer](https://www.google.com/intl/en/googlefinance/disclaimer/)

## Nasdaq last sales and consolidated data

| Symbol | Asset class | Primary price | Sunday trade ET | Friday secondary close | Observed ET |
| --- | --- | --- | --- | --- | --- |
| NVDA | STOCKS | $138.28 | 9:19 PM ET | $138.63 | 21:19:58 |
| AAPL | STOCKS | $346.07 | 9:25 PM ET | $345.69 | 21:25:09 |
| VOO | ETF | $669.11 | 9:20 PM ET | $669.35 | 21:20:38 |
| IBKR | STOCKS | $74.80 | 9:05 PM ET | $75.03 | 21:25:10 |
| SPCX | STOCKS | $132.46 | 9:25 PM ET | $132.02 | 21:25:11 |
| NVDA | STOCKS | $137.1635 | 9:36 PM ET | $138.63 | 21:37:01 |

Each initial info response reported `marketStatus="Global Trading Session"` and `primaryData.isRealTime=true`. At 21:37:01 the independent Nasdaq repeat showed NVDA at $137.1635, down from $138.28 at the 21:19:58 observation. The two requests were 17 minutes 3 seconds apart. The primary change fields were empty in the first sample. NVDA’s bid and ask were `N/A`. Nasdaq’s page attributes its real-time sales to Nasdaq Last Sale. The endpoint supplied no evidence of a consolidated price across all U.S. venues. The explicit Alpaca SIP request returned 401. The UTP plan applies its regular Level 1 data fees during the overnight session. [Nasdaq quote attribution](https://www.nasdaq.com/market-activity/stocks/nvda) · [Alpaca feed definitions](https://docs.alpaca.markets/us/docs/historical-stock-data-1) · [UTP data policy](https://www.nasdaqtrader.com/TraderNews.aspx?id=UTP2026-33)

## Recommended app data path

1. For overnight quotes, batch the watchlist through Yahoo v7 with `overnightPrice=true`. Match each symbol and require an overnight price and trade timestamp within the intended session. Show the venue, trade time and overnight change against the regular close. Keep the separate regular price and its date available.
2. If Yahoo lacks a usable quote, read Nasdaq’s `/info` endpoint with `assetclass=etf` for VOO and `stocks` for the other four. Require the session status and an in-session trade time. Identify the source when switching. Omit missing change or calculate it from a verified regular close from the same source. Nasdaq returned 138.63 for NVDA’s Friday secondary close while Yahoo returned 138.81. If neither supplies a current-session trade, show the last known price with its original time and session.
3. Keep Yahoo candles dated through their actual last bar. A Nasdaq line can show overnight points separately once its time labels are reconciled. TradingView confirms that Blue Ocean candles exist for NVDA. A native chart that needs consolidated candles requires a feed with verified SIP coverage and display rights. Yahoo prohibits redistribution. Nasdaq restricts public-site use to personal, noncommercial use unless separately authorized. These paths describe technical availability for the app. Distribution requires appropriate data rights. [Yahoo data policy](https://help.yahoo.com/kb/account/SLN2310.html) · [Nasdaq terms](https://www.nasdaq.com/legal)

## Android 0.1.1 baseline

At local main tip `48cc10b`, a fresh API 35 emulator ran the supplied debug APK in dark mode with `America/New_York` set. The installed package reported version 0.1.1, code 2. Its SHA-256 was `e6fed843b41ff5e68534f19a9fe27f96c123c0489d2b96fc9e66cb642307e481`. App logs recorded HTTP 200 for the NVDA chart requests. The screenshots came from the running app without injected prices. The emulator container stopped after capture.

At 21:20:38 the list showed NVDA 138.81 (−7.81%), with no overnight label. At 21:20:44 the 1D detail showed “At close” 138.81 and “After Hours” 133.63, −5.18 (−3.73%), at 7:59 PM EST. Its chart label was “1D · 15m”. Both prices matched Friday’s fields. The same evening’s Yahoo page had already displayed 138.29 at 21:19:39. [List screenshot](/home/zyin/market_viewer_notes/round3/baseline/baseline-list-dark.png) · [1D detail screenshot](/home/zyin/market_viewer_notes/round3/baseline/baseline-detail-1d-dark.png)
