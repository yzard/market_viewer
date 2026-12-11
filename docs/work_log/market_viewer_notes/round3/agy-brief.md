You are the DESIGNER for /home/zyin/dev/market_viewer (iOS Stocks visual language; existing docs/design/ tokens, detail.md, design-spec.md, mockups). Prefer your installed skills (high-end-visual-design, minimalist-ui, design-taste-frontend, stitch-design-taste, redesign-existing-projects). DESIGN ONLY: no Kotlin/XML, no build, no commit, no push. Do not touch files outside docs/design/.

New requirement: US 23/5 trading (started Sunday 6 Dec 2026 9:00 PM ET) plus holidays.
Sessions (ET): Overnight 9:00 PM–4:00 AM (Nasdaq overnight ends 3:55 AM), Pre-Market 4:00–9:30 AM, Regular 9:30 AM–4:00 PM, After Hours 4:00–8:00 PM. Daily pause 8:00–9:00 PM Mon–Thu. Trading week Sunday 9:00 PM through Friday 8:00 PM. Holiday Mon–Thu: closed during day, resumes 9:00 PM holiday evening. Friday/Monday holidays follow weekend pattern. Early-close days (e.g. Dec 24, day after Thanksgiving).
Official OHLC and regular change come only from the regular session; extended/overnight prints are shown separately.
Data caveat: Yahoo chart API currently has NO overnight bars; an overnight QUOTE (price/change/time) is available from another endpoint. Do not invent candles; show the overnight quote and session state, and indicate the chart gap.

Design (both themes):
1. Stock Detail header: regular "At close" line (official) + secondary extended line with session chip: "Overnight", "Pre-Market", "After Hours"; states for "Market closed" (weekend/holiday/pause), "Paused · resumes 9:00 PM", "Holiday · resumes 9:00 PM", "Early close 1:00 PM". Exact strings, colors per chip (tokens), timestamps "9:17 PM EST".
2. 1D candlestick chart shading by session: pre, regular, post, the 8–9 PM pause gap (hatched/empty band), overnight band (may have no candles; show a subtle "No overnight chart data" caption). Legend/axis treatment.
3. Watchlist row + widgets: when overnight/pre/post, price shown is the latest (extended) price? Decide iOS-like behavior: iOS Stocks list shows regular-close price with extended price beneath in detail only — pick and justify; specify a small session indicator (e.g., moon glyph for Overnight, sun for Pre-Market) if appropriate, keeping rows compact. Market-closed indicator only on weekend/holiday.
4. Refresh scheduling guidance: which sessions count as "open" for 1/5-min refresh.

Deliverables:
- docs/design/sessions.md (states table, exact strings, tokens, chart shading spec, list/widget behavior, time formatting)
- Update tokens.md/tokens.json (session chip colors, shading alphas, pause hatch)
- Update detail.md + design-spec.md + README.md index; append "Round 3 — 23/5 sessions" section to round2-conformance.md or new round3-conformance.md with implementation targets.
- HTML mockups + headless-Chrome PNGs in docs/design/mockups/ and mockups/png/:
  detail-overnight-dark.html/png, detail-overnight-light.html/png (NVDA, Overnight 138.07, 9:17 PM EST, At close 138.81 -7.81%),
  detail-paused-dark.html/png (8:30 PM Mon),
  detail-holiday-light.html/png (e.g. MLK Mon Jan 18 2027 2:00 PM: "Holiday · resumes 9:00 PM"),
  list-overnight-dark.html/png, widget-4x4-overnight-dark.html/png.
Print a file list summary and exit.
