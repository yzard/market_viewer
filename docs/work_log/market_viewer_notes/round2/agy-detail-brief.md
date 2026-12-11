You are the DESIGNER for /home/zyin/dev/market_viewer. Prefer your installed skills (high-end-visual-design, minimalist-ui, design-taste-frontend, imagegen-frontend-mobile, stitch-design-taste, redesign-existing-projects). DESIGN ONLY: do not edit Kotlin/XML/code, do not build, do not commit, do not push.

Round 2 already has a conformance checklist at docs/design/round2-conformance.md covering widget row counts, unavailable quote, search, news Custom Tabs, and defaults. Keep that file. Now ADD the stock DETAIL / candlestick design in the same iOS Stocks visual language (tokens.md / tokens.json / existing mockups).

Product:
1. Tapping a ticker on the watchlist, or tapping a search result, opens a Stock Detail screen.
2. The detail screen must include a candlestick (K-line) chart, not only the sparkline. Match iOS Stocks: large bold price, colored percent change (+/- and absolute), company name, ticker, range chips (1D / 1W / 1M / 3M / 1Y / 5Y — or the closest Yahoo-supported set; prefer those six), chart chrome (grid, volume optional if it fits the iOS look; after-hours / pre-market annotation if Yahoo provides it), green/red candles and the invert-gain-loss setting applied. Handle missing / after-hours data cleanly (empty chart state, "Market closed", unavailable candle ranges).
3. From detail: Add to Watchlist / Remove from Watchlist affordance. Back navigation.
4. Search stays: finding tickers works; choosing one opens THIS same detail page; adding to watchlist still works (Suggested section, manual-add hint, snackbar with View — already in round2-conformance.md).
5. Data: Yahoo v8 chart with appropriate range/interval combos for each chip (document the mapping). Session/crumb already exists in the app.

Deliverables under docs/design/:
- Update design-spec.md with a Stock Detail section (and any search navigation note). Keep existing sections.
- Update tokens.md / tokens.json if new tokens are needed (candle up/down, after-hours, chip selected/unselected, chart grid).
- Add docs/design/detail.md: exact measurements (dp/sp), range chip set + Yahoo range/interval mapping, candle body/wick widths, empty/after-hours/error states, invert-colors behavior, navigation from list and search.
- HTML mockups (self-contained) under docs/design/mockups/:
  - detail-dark-1d.html, detail-light-1d.html
  - detail-dark-1y.html, detail-light-1y.html (or 3M/1Y — one longer range)
  - detail-unavailable.html (missing data / closed market)
  Optionally detail-search-entry note is already covered by search.html; update search.html only if needed for "tap opens detail".
- Render PNGs with headless Chrome into docs/design/mockups/png/ for every new HTML (same approach as before).
- Update docs/design/README.md index to list the new files.
- Append a short "Stock Detail" section to round2-conformance.md with the target values implementers must hit (so Codex has one checklist).

Print a file list summary and exit.
