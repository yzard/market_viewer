# market_viewer — product brief (from Zhuo)

Android app, package `info.zhuoyin.marketviewer`, Kotlin + Jetpack Compose. Repo: ~/dev/market_viewer (local git only, never push).

## Reference: iOS Stocks app screenshot (dark), described precisely
- Pure black background.
- Large bold white title "Stocks"; directly under it a large gray date "December 6" (same large size, gray, semibold).
- Top-right: a dark rounded pill (dark gray fill) containing a "•••" more button and a search magnifier icon.
- One row per ticker, separated by thin hairline dividers (inset from left).
  - Left: bold white ticker (e.g. VOO), gray company name under it (e.g. "Vanguard S&P 500 ETF"), truncated with ellipsis.
  - Middle: small intraday sparkline (red when down, green when up) with a faint vertical gradient fill under the line; a dotted horizontal baseline at previous close on some rows.
  - Right: last price in white (669.37), under it a rounded filled capsule (red for loss, green for gain) with white percent text (-1.49%), right-aligned, fixed width.
- Rows in order: VOO, QQQ, IBKR, NVDA, SPCX (Space Exploration Technologies), AMD, AAPL, GOOG, AMZN, META, TSLA.
- Bottom: a rounded, blurred (frosted) sheet titled "Business News" with subtitle "From Yahoo Finance" and "yahoo!finance" logo text; can be expanded to show news.
- Gains green, losses red (system green/red).

## Required features
- Themes: dark, light, follow system.
- Watchlist: add tickers via search, remove tickers (swipe or edit mode), reorder optional. Defaults = list above.
- SPCX may not be a valid Yahoo symbol: missing quote/chart => row with placeholders/"unavailable" state; never crash/blank.
- Business News section from Yahoo Finance news.
- Data: Yahoo keyless endpoints (v8 chart range=1d interval=5m; v7 quote if no crumb needed, else derive from chart; v1 search for tickers+news; or Yahoo RSS). Document in docs/data-sources.md. Google Finance only as fallback.
- Home-screen widgets 2x2, 2x4, 4x4 in iOS Stocks widget style (compact type, ticker+name, sparkline, price, colored % change, clean rounded background). Widget list must scroll vertically. Account for Samsung One UI cell sizes on Fold cover + inner screens (targetCellWidth/Height, minWidth/Height, resizeMode, size-dependent layouts; no clipping).
- Settings, one option per row: (1) Refresh interval: 1 min, 5 min, 15 min, 30 min, 1 h, manual. WorkManager periodic min is 15 min, so 1/5 min need in-app foreground loop + AlarmManager or chained OneTimeWork for widgets; document trade-off. (2) Invert gain/loss colors. (3) Theme light/dark/system. All settings apply to app and widgets.
