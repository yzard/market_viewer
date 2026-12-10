# Portfolio P&L — Industry Research (`market_viewer` v0.1.9)

Focused study of how **TradingView Portfolios** and **Robinhood** present per-holding and whole-portfolio P&L (total `$` and `%`, today, YTD, all-time / since open), to ground the v0.1.9 **P&L / 盈亏** page ([pnl.md](pnl.md)). Extends the v0.1.6 study in [positions-research.md](positions-research.md). All sources were read on **2026-12-09**; anything not stated on an official page is marked **unverified** rather than inferred.

> Link maintenance: the TradingView holdings URL cited in positions-research.md (`/support/solutions/43000637145-holdings-page/`) now returns 404; the current page is [43000756132](https://www.tradingview.com/support/solutions/43000756132).

---

## 1. Comparison Table

| Aspect | TradingView Portfolios | Robinhood | `market_viewer` v0.1.9 decision |
|---|---|---|---|
| **Per-holding fields** | Position view: `Allocation`, `Qty`, `Avg price`, `Last price`, `Invested`, `Value`, `Unrealized gain` / `%`, `Daily gain` / `%`, `Total dividend`, `Total gain` / `%`, `Annualized yield`. Performance view: `Perf%` `1W / 1M / 3M / YTD / 1Y / 5Y / All time` [1] | Stock page "Your position": `Shares`, `Market value`, `Average cost`, `Portfolio diversity`, `Today's return`, `Total return` [8]. Holdings list sortable by `Last price`, `Percent change`, `Your equity`, `Today's return`, `Total return`, `Total percent change` [9] | Row: ticker, shares · avg, mark, market value, **Today / YTD / Since Open** each `$` + `%`. Sort by value / Today / YTD / Since Open / symbol |
| **Since open / unrealized** | `Unrealized gain = Value − Invested`; `% = Unrealized / Invested`; `Invested = Avg price × Qty`; `—` when no Invested [1] | `Total return = (Market price − Average cost) × Total shares` [10]; "since you opened the position if sold at the current market price" [8] | `Since Open = MV − totalCost`, `% = / totalCost` (same as Detail card `Unrealized P&L`) |
| **Today** | `Daily gain = Value today − Value yesterday`; `%` vs yesterday's Value; **if no position yesterday, vs Invested** [1]. Portfolio "Unrealized gain Last day" adjusts for shares bought/sold today, `%` = / Σ Value yesterday [3] | "made or lost … on that trading day" [8]. Portfolio day return vs previous **4 PM ET** close (crypto: 12 AM local), deposits/withdrawals excluded, "influenced by the Modified Dietz Method" [11]. Same-day-entry treatment: **unverified** | Unchanged v0.1.6 rule: prev regular close per US 23/5 trade date; **avg cost if opened today** |
| **YTD** | Per-holding `Perf% YTD` column [1]; portfolio "Portfolio change" chart has `Year to date` range, Performance view = **TWR** [4]. YTD baseline definition: **unverified** | Charts range "1 day to MAX" (stock page "1 day up to 5 year") [11][8]. A YTD label/baseline is **unverified** | `P_ye` = last **regular** daily close of prior calendar year (split-adjusted `close`), or avg cost if opened this year; `—` if unavailable |
| **All-time / total** | `Total gain = Realized + Unrealized`; **`Total gain %` uses TWR** `∏(1+HPᵢ) − 1` [2]; `Annualized yield` = XIRR [1]; ranges `1M 3M 6M YTD 1Y All time`, no 1D/1W, default 3M, `—` if history shorter than range [4] | `Total return` per position [10]; portfolio chart to `MAX` [11] | No realized P&L, no TWR/XIRR (no transaction ledger). "Since Open" only |
| **Portfolio total %** | `Unrealized gain % = Σ unrealized / Σ invested` → **dollar-weighted** [3]. Holdings `TOTAL` row: absolute values only, no %, no FX conversion [1] | Day: Modified Dietz [11] (= Σ Δ$ / Σ start value when no cash flows). Other ranges: **unverified** | **Dollar-weighted** `Σ $ / Σ baseline $` for all three periods |
| **Portfolio value** | Cash + market value of open positions [5] | "Investing" value with today's return [11] | Σ MV of USD positions (no cash) |
| **Extended hours** | **Unverified** for portfolios | 24 Hour Market; after-hours/overnight/pre-market changes shown "as compared to the market hours closing price" [12]; charts `Show all hours` toggle [11] | Mark = accepted extended/overnight print per positions.md §4.1, with `Incl. Overnight` badge |
| **Average cost** | **FIFO**, recomputed from remaining lots after partial sale [1] | "Cost per share of your current open position"; legacy method = buys only ÷ qty, resets at zero; may exclude fees, wash sales, **corporate actions**, ACATS [10] | One user-entered avg cost per ticker, auto split-adjusted |
| **Splits** | Splits are a separate transaction type suggested via "Portfolio Tips"; P&L/avg/value **don't reflect the split until the user accepts**; old automatic adjustment removed [6] | Price and share count adjust proportionally [13]; avg-cost effect **unverified** | Automatic idempotent adjustment via Yahoo `events=split` (positions.md §5) |
| **Currency in totals** | `TOTAL` row does no currency conversion [1] | USD account | Totals USD-only; non-USD rows shown separately with disclosure |
| **Empty state** | **Unverified** (not documented) | **Unverified** | Own design (pnl.md §8.1) |

### Yahoo v8 chart — prior year-end close (keyless), fetched 2026-12-09
`GET https://query1.finance.yahoo.com/v8/finance/chart/{AAPL|NVDA}?period1=1766188800&period2=1767398400&interval=1d` (Dec 20, 2025 → Jan 3, 2026):
- `meta.exchangeTimezoneName = "America/New_York"` (`gmtoffset −18000`).
- Daily `timestamp`s are the **09:30 ET session open** (`1767191400` = 2025-12-31 14:30 UTC); Dec 25 and Jan 1 absent.
- `indicators.quote[0].close` is the split-adjusted close; `indicators.adjclose[0].adjclose` is additionally dividend-adjusted (lower): AAPL Dec 31, 2025 `close 271.86` / `adjclose 270.9162`; NVDA `186.50` / `185.7677`. No split occurred in the window, so split re-adjustment of `close` was not directly observed (this is observed, undocumented Yahoo behavior that the app's split-adjusted charts already rely on — hence the refetch-after-split rule in pnl.md §5.3).
- Conclusion: take the last bar dated `<= Dec 31` in the exchange zone and use **`close`**, not `adjclose`.

---

## 2. Cited Sources

1. TradingView — Holdings page: https://www.tradingview.com/support/solutions/43000756132
2. TradingView — Portfolio summary: Total and Realized gain (TWR): https://www.tradingview.com/support/solutions/43000756023-portfolio-summary-total-and-realized-gain/
3. TradingView — Unrealized gain (portfolio): https://www.tradingview.com/support/solutions/43000756017/
4. TradingView — Portfolio change chart (ranges, TWR performance): https://www.tradingview.com/support/solutions/43000756018/
5. TradingView — Portfolio value: https://www.tradingview.com/support/solutions/43000756016/
6. TradingView blog — Stock split handling in Portfolios: https://www.tradingview.com/blog/en/stock-split-handling-in-portfolios-60319/
7. TradingView — Portfolios overview / Analysis (monthly TWR, yearly switcher): https://in.tradingview.com/support/solutions/43000760937-tradingview-portfolios-track-your-assets-know-your-trades/ · https://in.tradingview.com/support/solutions/43000756106-analysis-portfolio-profitability/
8. Robinhood — Viewing stock detail pages ("Your position"): https://robinhood.com/us/en/support/articles/viewing-stock-detail-pages/
9. Robinhood — Investing tools (holdings sort options): https://robinhood.com/us/en/support/articles/investing-tools/
10. Robinhood — Average cost (Total return formula): https://robinhood.com/us/en/support/articles/average-cost/
11. Robinhood — Using charts (ranges, day return basis, Modified Dietz): https://robinhood.com/us/en/support/articles/using-charts/
12. Robinhood — 24 Hour Market: https://robinhood.com/us/en/support/articles/24hour-market/
13. Robinhood — Mergers, stock splits, and more: https://robinhood.com/us/en/support/articles/mergers-stock-splits-and-more/
14. Yahoo Finance v8 chart endpoint (keyless, used by the app since v0.1.6): `https://query1.finance.yahoo.com/v8/finance/chart/{symbol}`

Note on [12]: as fetched, the 24 Hour Market article describes the regular-hours "Today" change as relative to the "market hours opening price", which conflicts with [11] (previous 4 PM close). We follow [11] and our own shipped rule; the conflict does not affect our design.

---

## 3. Conclusions for `market_viewer` v0.1.9

1. **Three periods, each in `$` and `%`, per holding and in total, is the industry shape.** TradingView exposes Daily / Unrealized / Total gain plus a YTD performance column; Robinhood exposes Today's return and Total return. Our Today / YTD / Since Open matches the user's request and maps onto these without claiming metrics we cannot compute.
2. **Dollar-weighted totals are the honest aggregate for our data model.** TradingView's portfolio Unrealized gain % is literally Σ gain / Σ invested; Robinhood's day return (Modified Dietz) collapses to Σ Δ$ / Σ start value when there are no cash flows. TWR/XIRR (TradingView's Total gain % and Annualized yield) require a dated transaction ledger; we store one aggregated position per ticker, so offering them would be fabricated. Hence: `Total% = Σ $ / Σ baseline $` for each period, and the page never uses the word "return" for a performance-reporting metric.
3. **YTD baseline must be explicit and sourced.** Neither platform documents its YTD baseline publicly. We define it precisely (last regular daily close of the prior calendar year, split-adjusted, trade-date year) and source it keylessly from Yahoo v8 `close` — never `adjclose` (dividend-adjusted) and never an estimate. Opened-this-year positions use cost, matching TradingView's "no position yesterday → use Invested" principle applied to the year boundary.
4. **Today stays the v0.1.6 rule.** TradingView's "no position yesterday → vs Invested" confirms the same-day-entry cost baseline already shipped; previous 4 PM close (Robinhood [11]) confirms the carried-position baseline.
5. **Show `—`, don't guess.** TradingView shows `—` for missing Invested and for ranges with insufficient history; we apply the same to missing quotes and missing year-end closes, plus explicit "excludes …" disclosure on totals.
6. **No currency mixing.** TradingView's totals do no FX conversion; we keep USD totals USD-only and disclose non-USD rows.
7. **Our automatic split adjustment is stricter than TradingView's** (which now waits for user acceptance) and matches brokerage behavior; the YTD baseline must therefore be refetched after any split so `P_ye` and the adjusted avg cost stay in the same post-split units (pnl.md §5.3).
