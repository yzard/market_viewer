# Market schedules and trade dates

Market Viewer resolves the listing before it selects a session or draws a chart. The US calendar uses America/New_York, including daylight saving time. The first live overnight session began on Sunday, December 6, 2026, at 9 PM. [NYSE extended-hours FAQ, pages 1–2](https://www.nyse.com/publicdocs/nyse/NYSE_Extended_Hours_Trading_FAQ.pdf)

## US sessions

| Session | Start ET | End ET | On an early close |
| --- | --- | --- | --- |
| Overnight, Nasdaq listing | 9 PM on the preceding date | 3:55 AM | Same |
| Overnight, Arca calendar | 9 PM on the preceding date | 4 AM | Same |
| Pre-market | 4 AM | 9:30 AM | Same |
| Regular | 9:30 AM | 4 PM | Ends at 1 PM |
| After hours | Regular close | 8 PM | 1 PM to 5 PM |
| Daily pause | End of after hours | 9 PM | Applies if the next date is a trading day |

Each interval includes its start and excludes its end. The Nasdaq matching engine stops at 3:55 AM. During the five-minute handoff (3:55–4:00 AM), the app keeps the Overnight label, excludes new Nasdaq overnight prints timestamped at or after 3:55 AM, and holds the last valid pre-3:55 AM overnight print idempotently across refreshes rather than clearing it to an empty state. Arca continues trading eligible US securities until 4 AM and keeps accepting prints through 3:59:59 AM while retaining its last valid overnight print across transient empty polls. At 4:00 AM, all US 23/5 tickers transition deterministically to Pre-Market and show a single stable awaiting-quote state until their first accepted pre-market print arrives (never alternating back to overnight or missing-overnight). See [sessions.md](design/sessions.md) §4.5 and [round7-v018.md](design/round7-v018.md) §2. [Nasdaq global trading hours FAQ](https://www.nasdaq.com/docs/nasdaq-global-trading-hours-faqs) · [Nasdaq launch schedule](https://www.nasdaqtrader.com/TraderNews.aspx?id=ETA2026-72)

The app assigns a trade from 9 PM through 11:59:59 PM to the next calendar date. From midnight to 8 PM, it uses the local date. Sunday at 9 PM therefore opens Monday’s chart. The consolidated market data processor starts its accounting day at 8 PM. Exchange executions start at 9 PM. [NYSE Arca RM-26-08, section II.E and footnote 10](https://www.nyse.com/publicdocs/nyse/markets/nyse-arca/rule-interpretations/2026/Extended_Hours_Trading_%28Arca_Equities%29_%2811.10.2026%29.pdf)

The 1D axis runs from 9 PM on the preceding date to 8 PM on the trade date. The app places candles and last sales at their actual times. A regular early close moves the close marker to 1 PM and the end of trading to 5 PM. On an early close, the 1D axis ends at the last extended-session boundary. During a closure the chart shows the latest completed trading day. The next open is the start of the next eligible session. Regular prices and statistics use regular-session observations.

## Venue selection

The metadata fields are Yahoo v7 `exchange` and `quoteType`, or v8 `exchangeName` and `instrumentType`. A recognized listing takes precedence over Yahoo’s trading-period metadata. Default symbols have a listing hint for the first frame before a response arrives.

| Listing or contract | Calendar used |
| --- | --- |
| NMS, NGM, NCM and Nasdaq display aliases | US 23/5 with the Nasdaq overnight cutoff |
| NYQ, PCX, ARCX, ASE, BTS, BATS and corresponding exchange names | US 23/5 with the Arca overnight cutoff |
| TOR or .TO | TSX regular hours in Toronto, 9:30 AM to 4 PM. Canadian holidays and Christmas Eve early close apply. |
| LSE or .L | London continuous trading, 8 AM to 4:30 PM. UK market holidays and the 12:30 PM Christmas Eve and New Year’s Eve closes apply. |
| HKG or .HK | Hong Kong ordinary equities. Continuous sessions run 9:30 AM to noon and 1 PM to 4 PM. The published 2026–27 holidays and half days apply. Auctions and special extended-morning securities are outside this model. |
| Cryptocurrency, CCC, or a crypto symbol such as BTC-USD | Continuous trading with a UTC calendar day |
| CME equity index futures, including ES, NQ and their micro contracts | Globex opens at 5 PM Chicago time and ends at 4 PM the following trading day. Product periods supply holiday exceptions. |
| Other contracts, unknown exchanges or unavailable calendar years | Timestamped exchange periods in the provider’s time zone. The app can show the next open only when the response includes it. |

US National Market System securities can trade overnight on Arca regardless of their listing exchange. A NYSE listing keeps its NYSE identity. The schedule label names Arca as the overnight venue. The listing-based cutoff is an app convention. A quote can come from a different trading venue, such as Blue Ocean. [NYSE Arca RM-26-08, section I](https://www.nyse.com/publicdocs/nyse/markets/nyse-arca/rule-interpretations/2026/Extended_Hours_Trading_%28Arca_Equities%29_%2811.10.2026%29.pdf)

Non-US calendars follow the local exchange. CME publishes product-specific holiday adjustments. Unknown futures contracts use their own reported periods. [TSX calendar](https://www.tsx.com/en/trading/calendars-and-trading-hours/calendar) · [London business days](https://www.londonstockexchange.com/en/resources/markets-products/business-days) · [Hong Kong trading hours](https://www.hkex.com.hk/Global/Exchange/FAQ/Securities-Market?sc_lang=en) · [Hong Kong holidays for 2026](https://www.info.gov.hk/gia/general/202505/16/P2025051300353p.htm) · [Hong Kong holidays for 2027](https://www.info.gov.hk/gia/general/202605/15/P2026051400300.htm) · [CME equity index hours](https://www.cmegroup.com/markets/equities/sp-500-and-nasdaq-100-futures.html) · [CME holiday hours](https://www.cmegroup.com/trading-hours)

## US holidays and early closes

These dates refer to the trade date. A full closure cancels the overnight session that would start the preceding evening. The tables and regulatory sources were retrieved December 6, 2026 ET. [Nasdaq US holiday schedule](https://www.nasdaq.com/market-activity/stock-market-holiday-schedule) · [Nasdaq 2027 calendar](https://www.nasdaq.com/docs/2027-trading-calendar) · [NYSE hours and calendars](https://www.nyse.com/trade/hours-calendars)

| Full closure | 2026 | 2027 |
| --- | --- | --- |
| New Year’s Day | Thu Jan 1 | Fri Jan 1 |
| Martin Luther King Jr. Day | Mon Jan 19 | Mon Jan 18 |
| Washington’s Birthday | Mon Feb 16 | Mon Feb 15 |
| Good Friday | Fri Apr 3 | Fri Mar 26 |
| Memorial Day | Mon May 25 | Mon May 31 |
| Juneteenth | Fri Jun 19 | Fri Jun 18, observed |
| Independence Day | Fri Jul 3, observed | Mon Jul 5, observed |
| Labor Day | Mon Sep 7 | Mon Sep 6 |
| Thanksgiving | Thu Nov 26 | Thu Nov 25 |
| Christmas | Fri Dec 25 | Fri Dec 24, observed |

| Scheduled change | 2026 | 2027 |
| --- | --- | --- |
| Thanksgiving Friday, regular close 1 PM and late close 5 PM | Nov 27 | Nov 26 |
| Christmas Eve, regular close 1 PM and late close 5 PM | Dec 24 | Full holiday on Dec 24 |
| July regular early close | None | None |

The rule generator uses the third Mondays in January and February, the last Monday in May, the first Monday in September and the fourth Thursday in November. Gregorian Easter minus two days gives Good Friday. Fixed holidays on Sundays shift to Monday. Saturday holidays shift to Friday, except New Year’s Day. December 31, 2027 stays open. A trading July 3, Thanksgiving Friday and a trading December 24 close early. Later years are rule projections. Unscheduled closures require an exchange notice.

Under 23/5, Monday through Thursday holidays resume at 9 PM that evening if the following date trades. A Friday holiday resumes Sunday night. A Monday holiday suppresses Sunday night. The app uses the published holiday dates and applies the requested rules to historical clock scenarios, including Thanksgiving 2026 before launch.

| Example | Last trading time | Next trading time |
| --- | --- | --- |
| Thanksgiving 2026 rule scenario | Wed Nov 25, 8 PM | Thu Nov 26, 9 PM for Fri Nov 27 |
| Christmas 2026 | Thu Dec 24, 5 PM | Sun Dec 27, 9 PM for Mon Dec 28 |
| New Year 2027 | Thu Dec 31, 8 PM | Sun Jan 3, 9 PM for Mon Jan 4 |
| MLK Day 2027 | Fri Jan 15, 8 PM | Mon Jan 18, 9 PM for Tue Jan 19 |

## Differences and qualifications

The Nasdaq FAQ describes the launch conditionally. Its December launch notice confirms December 6. Its November session notice specifies 3:55 AM. The holiday page groups pre-market, overnight and after hours under a single Global Trading Session label. The app shows these periods separately. [Nasdaq launch reminder](https://www.nasdaqtrader.com/TraderNews.aspx?id=ETA2026-77) · [Nasdaq session schedule](https://www.nasdaqtrader.com/TraderNews.aspx?id=ETA2026-72)

The regular holiday table gives 1 PM early closes. The Arca FAQ supplies the 5 PM late close on Christmas Eve 2026. Nasdaq’s Thanksgiving notice also specifies 5 PM. The current NYSE calendar attaches a 5 PM late-close footnote to Christmas 2027 without naming the shortened trade date. The app interprets that footnote as a 5 PM Arca close on the preceding trading day, Thursday, December 23. It keeps the 4 PM regular close. Nasdaq has no corresponding published late-session exception for that date. [NYSE hours and calendars](https://www.nyse.com/trade/hours-calendars) · [Nasdaq early-close notice](https://www.nasdaqtrader.com/TraderNews.aspx?id=ETA2026-69)

The design illustrates SPCX as unavailable. The live Yahoo batch identified SPCX as an NMS equity and returned both regular and overnight prices. Market Viewer uses that listing and its live data.
