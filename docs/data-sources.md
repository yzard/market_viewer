# Market data sources

Market Viewer requests quotes, ticker matches, and news directly from Yahoo Finance. It also supports Google Finance quotes and Yahoo RSS headlines.

## Yahoo session

The app uses OkHttp with a browser user agent. One application process shares one cookie jar and one crumb, a token that Yahoo ties to its cookies.

1. Request `https://fc.yahoo.com/`. OkHttp saves applicable cookies even when the response is HTTP 404.
2. If the jar contains no cookie for the query host, request `https://finance.yahoo.com/`.
3. Request `https://query1.finance.yahoo.com/v1/test/getcrumb` with the cookies. Accept a successful, nonempty token response. Reject HTML and error text.
4. Append the token as the URL-encoded `crumb` parameter to each chart or search request. OkHttp attaches cookies that match the host and path.

The jar respects cookie expiration. The session ends when the process exits. DataStore saves prices and articles across app restarts. Session credentials stay in memory.

The session locks cookie and token setup. HTTP 401 without a retry delay triggers one new session attempt after 1.5 seconds. Repeated rejection or failed setup without a server delay pauses session setup for five minutes.

The app spaces request starts at least 250 ms apart and permits two in flight per source. These are local safeguards. All Yahoo hosts share one budget, including public charts and RSS. Google Finance and Nasdaq have separate budgets. An HTTP 429 pauses that source for the server's Retry-After interval or 60 seconds when no positive delay is supplied. Other failures with Retry-After also pause the source. The app saves deadlines across restarts and rechecks queued requests before sending.

## Endpoints and fields

Each Yahoo URL below uses HTTPS and the session described above. For an ordinary request failure or an unreadable response, the app tries the same path on `query2.finance.yahoo.com` once. Session rejection uses the shared retry and cooldown.

| Purpose | Endpoint | Response |
| --- | --- | --- |
| Quote and chart | `https://query1.finance.yahoo.com/v8/finance/chart/{symbol}?range=1d&interval=5m&crumb={crumb}` | Price from `chart.result[0].meta.regularMarketPrice`. Baseline from `meta.chartPreviousClose` or `meta.previousClose`. |
| Ticker search | `https://query1.finance.yahoo.com/v1/finance/search?q={query}&quotesCount=12&newsCount=0&crumb={crumb}` | `quotes[].symbol`, `longname` or `shortname`, `exchDisp`, and `quoteType`. |
| Business News (on demand) | `https://query1.finance.yahoo.com/v1/finance/search?q=market&quotesCount=0&newsCount=15&crumb={crumb}` | `news[].title`, `link`, `publisher`, and `providerPublishTime` in epoch seconds. Optional `thumbnail.resolutions[].url` and `relatedTickers`. |
| Prior trading day (v0.1.9 1D pager) | `https://query1.finance.yahoo.com/v8/finance/chart/{symbol}?period1={21:00 ET D−1}&period2={20:00 ET D}&interval=5m&includePrePost=true&crumb={crumb}` | 5-minute bars from 4:00 AM to 8:00 PM ET. Yahoo returns no overnight (9 PM–4 AM) bars for past days. The day's regular close comes from the `1d` bar `close` in the cached 1M history (split-adjusted; not `adjclose`). The app caches up to 5 prior days in memory. |
| Fallback quote | `https://www.google.com/finance/quote/{SYMBOL}:{EXCHANGE}?hl=en` | The listing page includes a price, previous close, and optional regular-session history. |
| Fallback news | `https://feeds.finance.yahoo.com/rss/2.0/headline?s=SPY&region=US&lang=en-US` | RSS item title, link, publication date, and optional source. The feed covers SPY and the broader market. |

The Yahoo chart supplies intraday observations in `indicators.quote[0].close`. A missing regular price leaves the quote unavailable. Null bars keep their positions on the time axis. The percentage change equals 100 × (price − previous close) / previous close. A missing or nonpositive baseline gives an unavailable change.

## Fallbacks and cache

Google Finance embeds JSON in its listing page. The parser checks the symbol and exchange before it accepts a price. In the `ds:2` quote record, field 5 contains the price vector and field 7 contains the previous close. In `ds:9`, field 3 contains trading sessions. The parser takes prices from session type 1 and excludes extended hours. A page with a price and no history shows a dashed sparkline. A changed page format can prevent parsing.

The Google fallback uses a recognized NASDAQ, NYSE, or NYSE Arca listing from the ticker record. The app also knows the exchanges of its built-in US stock and ETF choices. An unknown exchange leaves the fallback unavailable. Yahoo handles other listings through its chart endpoint.

Ticker search waits 300 milliseconds after typing stops. Built-in suggestions and manual entry remain available if Yahoo search fails. News parsing requires a title and an HTTP or HTTPS link. In v0.1.9 an article opens only through `openNews(url)`: a plain `ACTION_VIEW` for http and https links. It never throws. RSS items without a named source display the feed name. The RSS fallback supplies no ticker tags or thumbnails.

A refresh saves quote results. Opening Business News fetches market headlines. Expanding News in Stock Detail fetches up to ten headlines with the ticker as the search query. An RSS request for the same ticker supplies the fallback. Both views reuse headlines for five minutes. A failed request preserves the last saved value and enables retry. A missing Yahoo chart on both query hosts clears the old quote. The watchlist keeps its row. The displayed update time records when the app fetched the data.

## Live observations on December 6, 2026

| Client | Observed result |
| --- | --- |
| Host curl, Yahoo | The cookie endpoint returned HTTP 404 and set a cookie. The crumb request with that cookie returned HTTP 429, including with the app's user agent. The landing page returned HTTP 200. Host curl obtained no usable crumb. |
| API 35 emulator, app OkHttp client | The cookie endpoint returned HTTP 404. The crumb endpoint returned HTTP 200. Authenticated query1 chart requests returned HTTP 200 for all 11 default tickers, each with 79 five-minute observations. VOO returned 669.37 against 679.48. SPCX returned 132.01 against 138.74. |
| API 35 emulator, Business News and ticker search | Authenticated query1 search returned HTTP 200 and 15 market articles. Entering NVDA on the app's search screen returned NVIDIA Corporation. |
| Host curl, Google Finance | The VOO listing on NYSE Arca returned HTTP 200. Its quote record contained 669.37 and 679.48. Its regular session contained 386 observations. |
| Host curl, Yahoo RSS | The SPY headline feed returned HTTP 200 with 20 items. The older news/rssindex URL returned HTTP 404. |

The emulator used Yahoo for the captured watchlist and news. The fallback page and feed received host probes and parser tests. The emulator session did not need query2 or either fallback. These observations describe version 0.1.1.

## Stock Detail history

Stock Detail uses the same authenticated v8 chart endpoint and query2 retry as the watchlist. The range selector sends these parameters.

| Chip | range | interval | includePrePost |
| --- | --- | --- | --- |
| 1D | 1d | 5m | true |
| 1W | 5d | 30m | false |
| 1M | 1mo | 1d | false |
| 3M | 3mo | 1d | false |
| 1Y | 1y | 1wk | false |
| 5Y | 5y | 1mo | false |

The parser pairs each timestamp with its open, high, low, close, and volume by index. It skips incomplete or inconsistent OHLC records. For a 1D series above 80 bars, the app combines up to three bars within each session and trade date. The combined candle retains the first open, last close, highest high, lowest low, and total volume. Axis labels use the exchange time zone. The current regular-session price stays separate from extended-hours trades.

## Overnight data in 0.1.2

The app requests the watchlist in batches of up to 50 symbols. The quote’s listing, trade time and regular close travel with the cached price. A market clock resolves the session even when Yahoo reports CLOSED or supplies Friday’s chart metadata.

| Priority and purpose | HTTPS endpoint | Accepted fields |
| --- | --- | --- |
| 1. Yahoo overnight quote | `query1.finance.yahoo.com/v7/finance/quote?symbols=…&overnightPrice=true` | `quoteResponse.result[].overnightMarketPrice`, `overnightMarketTime`, `overnightMarketChange`, `overnightMarketChangePercent` and `quoteSourceName`. Percent values use percentage points. |
| 2. Nasdaq overnight quote | `api.nasdaq.com/api/quote/{symbol}/info?assetclass=stocks` or `etf` | Matching symbol, Global Trading Session, dated ET sale time and positive primary last sale. Secondary regular close supplies a same-source delta when available. |
| 3. Google Finance overnight quote | `www.google.com/finance/quote/{symbol}:{listing}?hl=en` | Matching symbol and listing, extended price/change/percent in slot 16, Unix trade time in slot 18. The visible Overnight row must agree on price and minute. |
| Regular prices and statistics | Yahoo v7 and v8 | `regularMarketPrice`, `regularMarketTime`, `regularMarketPreviousClose`, regular open, high, low and volume. The v8 regular-session candles supply missing statistics. |
| Overnight line | `api.nasdaq.com/api/quote/{symbol}/chart?assetclass=stocks` or `etf` | Real `chart[].y` last sales, `x` wall times, `z.dateTime` ET labels and dated `timeAsOf`. Isolated observations appear as dots. |

The app attempts an unauthenticated v8 chart request when Yahoo session setup fails. All fallback paths use the same chart window. Price fields such as Yahoo’s `fulldayPrice` and `fulldayChange` cannot establish candle values.

On December 6, 2026, the reference probe saw the default Yahoo batch report CLOSED at 9:19:46 PM ET. The opted-in batch returned Blue Ocean ATS quotes at 9:21:01 and 9:37:01 PM. Nasdaq returned overnight sales between 9:19:58 and 9:25:11 PM. Google showed Overnight at 9:19:58 PM. Yahoo’s intraday bars still ended Friday during probes from 9:19:48 to 9:26:16 PM. [Endpoint observations and samples](round3-live-findings.md)

At 9:20:38 PM, Nasdaq’s first NVDA chart point showed 9 PM ET and 136.05. Treating its numeric time as Unix milliseconds placed it at 4 PM ET. The parser reads the encoded date and time as New York wall time. It requires the visible minute to agree and rejects points outside the session or after the response time. A single price supplies one point. Missing minutes stay empty across gaps longer than five minutes. [Chart observations](round3-live-findings.md)

These services have different venue coverage and display rights. Blue Ocean ATS and Nasdaq Last Sale identify their own feeds. The probes did not establish consolidated tape coverage. Public access does not grant redistribution rights. Google requires prior consent for reprocessing or redistribution. [Yahoo data terms](https://help.yahoo.com/kb/account/SLN2310.html) · [Nasdaq terms](https://www.nasdaq.com/legal) · [Google Finance disclaimer](https://www.google.com/intl/en/googlefinance/disclaimer/) · [UTP data policy](https://www.nasdaqtrader.com/TraderNews.aspx?id=UTP2026-33)

## Detail and watchlist values in 0.1.3

The 1D chart compares the default Nasdaq series with the series from `charttype=real`. It uses the latest final sale time. If both times match, it uses the longer series. An amber caption marks a chart that ends more than ten minutes before the displayed overnight quote. The chart never extends a line to the quote time.

The idle chart readout and Key Statistics use the same dated regular session. When Yahoo omits the official Open, the app uses the first regular bar open and labels that fallback. Holding a candle shows its own values and time. Holding an overnight sale shows its price.

The list and widgets use the regular price, regular percent change and regular sparkline. Extended quotes have a separate label. The small widget pairs its moon with a fixed close-date caption. The other two sizes show the extended price and percent. During overnight trading, the large widget header shows the next trading date.

## Stock splits

For a held symbol the app requests Yahoo Finance v8 chart with `interval=1d&events=split` from the entry date through the current time. It reads the event date in the listing’s timezone. For example, the NVDA fixture for June 10, 2024 has numerator 10 and denominator 1. Ten shares at $1,184 become 100 shares at $118.40. The stored event ID is `NVDA:2024-06-10:10:1`. Shares and cost are stored exactly as entered. The app applies only events with an ex-date after both the entry date and the date the shares or cost were last entered (`basisDate`), up to today, and ignores recorded IDs. A missing response leaves the holding intact.
