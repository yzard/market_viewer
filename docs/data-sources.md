# Yahoo Finance data

The app sends HTTPS GET requests directly to Yahoo. All requests use URL-encoded symbols or search terms and a browser-style user agent. The app uses the chart response for both prices and intraday history. It runs without API keys, cookies, or a crumb token.

| Purpose | Primary endpoint |
| --- | --- |
| Quote and intraday bars | `https://query1.finance.yahoo.com/v8/finance/chart/{symbol}?range=1d&interval=5m` |
| Ticker search | `https://query1.finance.yahoo.com/v1/finance/search?q={query}&quotesCount=12&newsCount=0` |
| Business News | `https://query1.finance.yahoo.com/v1/finance/search?q=market&quotesCount=0&newsCount=15` |

Each request first tries `query1.finance.yahoo.com`. A connection failure, HTTP error, invalid JSON, or missing chart triggers one attempt with the same path on `query2.finance.yahoo.com`. Each attempt allows five seconds to connect and 7.5 seconds to read. The client requests at most four ticker charts at a time. One news request can run alongside them.

## Prices and sparklines

The parser reads `chart.result[0].meta.regularMarketPrice` for the price. If the price is missing, it uses the last valid close from `indicators.quote[0].close`. The array supplies the sparkline in time order. Null bars keep their positions on the time axis. The renderer connects the available observations.

The baseline uses `meta.chartPreviousClose`, with `meta.previousClose` as its fallback. Percentage change equals `100 × (price − previousClose) / previousClose`. A missing or nonpositive baseline gives an unavailable change. The renderer draws a dotted baseline when the previous close falls within the plotted range and there is enough horizontal space.

A missing quote keeps the watchlist row and company name. The price shows a dash, and the change shows `N/A`. Small widgets use a dash for both fields. The app never assigns a sample price to a real watchlist entry.

## Search and news

Search starts after 300 milliseconds without a query change. Results use `quotes[].symbol`, `longname` or `shortname`, `exchDisp`, and `quoteType`. Duplicate symbols appear once. The app offers a manual add for a symbol-shaped query if Yahoo returns no results or search fails.

Articles use `news[].title`, `link`, `publisher`, and `providerPublishTime` in epoch seconds. Optional `thumbnail.resolutions[].url` supplies an image. Optional `relatedTickers` supplies watchlist filters and ticker labels. The app drops articles that lack a headline or a valid HTTP or HTTPS link. A failed thumbnail frees its space for the headline.

## Cache and failures

DataStore saves the ordered watchlist, settings, and last quote and news snapshot on the device. A refresh commits its results together. A connection, parsing, or rate-limit failure preserves the affected ticker's last quote. The list shows a retry action and the age of saved data. A definitive missing chart clears that ticker's cached quote. News has its own retry state and retains previously loaded articles on failure.

The 2026-12-06 host probes returned HTTP 429 for the VOO chart, the SPCX chart on query2, ticker search, and the v7 quote endpoint. The app omits v7 and derives quotes from v8. Those probes establish the rate limit seen on this host. Fixture tests cover successful responses, partial data, and missing charts.
