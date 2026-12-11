# Round 3 refinement from Zhuo (authoritative; overrides earlier round-3 brief where they differ)

1. Schedule first, then draw. Before charting, resolve each ticker's trading schedule from its exchange: listing exchange, the venue's sessions, holidays, early closes. Use that schedule (not hard-coded 4 AM–8 PM) to place session boundaries and open/close markers on 1D candles (regular 9:30 open, 4:00 close, session shading, pause).
- US NMS stocks/ETFs (Yahoo exchange codes NMS/NGM/NCM/NYQ/PCX/ASE/BTS etc.): all NMS securities are eligible overnight on NYSE Arca and Nasdaq 23/5, including NYSE-listed names. Use the 23/5 calendar.
- Non-US or other venues (e.g. .TO, crypto, futures): use that venue's own schedule. Yahoo tradingPeriods is fallback only.
- Holidays and early closes from the official NYSE/Nasdaq holiday schedule, not a guess.
- Put the schedule model and its sources in docs/market-schedule.md.

2. Trade-date rule (official docs):
- NYSE Arca RM-26-08 and NYSE extended-hours FAQ: trades 9:00 PM to before midnight carry the NEXT calendar day's trade date; midnight to 4:00 AM carry the same day's. SIP trade date runs 8:00 PM prior day to 8:00 PM.
- Nasdaq global trading hours FAQ: 9 PM to midnight reported with next calendar day's trade date; midnight to 8 PM current day.
- So Sunday 9:00 PM is the start of MONDAY's trading day and must be drawn as Monday's open on the 1D chart. A 1D chart for trading day D spans 9:00 PM on D-1 through 8:00 PM on D.
- Nasdaq overnight ends 3:55 AM, NYSE Arca 4:00 AM.
- Holiday Mon–Thu: overnight reopens 9:00 PM on the holiday evening for the next trade date.
- Daily candles, week ranges and change calculations group by this trade date, not calendar date.
- Regular-session OHLC and official close stay regular-only.

Sources to cite (fetch to confirm; note differences):
- https://www.nyse.com/publicdocs/nyse/NYSE_Extended_Hours_Trading_FAQ.pdf
- https://www.nyse.com/publicdocs/nyse/markets/nyse-arca/rule-interpretations/2026/Extended_Hours_Trading_(Arca_Equities)_(11.10.2026).pdf
- https://www.nasdaq.com/docs/nasdaq-global-trading-hours-faqs
- https://www.nasdaq.com/market-activity/stock-market-holiday-schedule

Required evidence: resolved schedule for each default ticker (VOO QQQ IBKR NVDA SPCX AMD AAPL GOOG AMZN META TSLA); a 1D shot showing the Sunday 9 PM bar as Monday's first bar if any overnight data exists (if none, say so and show the session/trade-date layout without invented candles). Tests for trade-date assignment (Sun 9 PM, 11:59 PM, 00:00, 3:55/4:00, 8 PM boundary) and holiday cases.
