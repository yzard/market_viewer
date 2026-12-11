# the designer — v0.1.9 Portfolio P&L design summary (2026-12-09)

Repo `/home/zyin/dev/market_viewer` @ `f2eecf9` (0.1.8). Docs only, left uncommitted; no push, no remote changes, no Kotlin.

## Files
New:
- `docs/design/pnl-research.md` — TradingView Portfolios vs Robinhood comparison table, 14 cited URLs read on 2026-12-09, conclusions, verified Yahoo v8 year-end close check.
- `docs/design/pnl.md` — full page spec (menu, navigation, formulas, YTD source and cache, layouts, states, a11y, strings, 12-point conformance).
- `docs/design/round8-v019.md` — round-8 hub with a P&L section (decisions P1–P12). The parallel "agy" design run failed Google auth (see `agy-design.log`), so the other v0.1.9 sections are not written yet.
- Mockups (`docs/design/mockups/`) with `@2x` PNGs in `png/`, all under 300 KB:

| Mockup | PNG size |
|---|---|
| `pnl-overview-dark` | 178 KB |
| `pnl-overview-light` | 179 KB |
| `pnl-overview-zh-dark` | 181 KB |
| `pnl-empty-dark` | 91 KB |
| `pnl-two-pane-dark` (extra, 1100×840 table layout; quantized) | 135 KB |

Modified:
- `docs/design/README.md` — added the 3 docs, a v0.1.9 mockup table and handoff item 11.

## Key decisions
- **Menu:** `P&L` / `盈亏` is the first `•••` item and is always shown. Proposed v0.1.9 order: P&L, Edit Watchlist, Positions, Settings, with Refresh Now removed per the Dec 9 list.
- **Where it opens:** a full-screen overlay on phones (`page = "PnL"`). On two-pane it replaces the right pane in place, and becomes a sortable table at 600 dp and wider.
- **Today:** the existing `returns()` Day P&L, unchanged.
- **Since Open:** `MV − totalCost`, which equals the Detail card's Unrealized P&L.
- **YTD baseline:** the last regular daily `close` of year `tradeDate.year − 1`.
  - Uses `close`, not `adjclose`. Yahoo's `adjclose` is dividend-adjusted (verified on AAPL and NVDA, Dec 31 2025: close 271.86 / 186.50).
  - Positions opened this year use avg cost instead.
  - If the close is missing, YTD shows `—` with a disclosure. It never falls back to an estimate.
- **YTD source:** Yahoo v8 chart for Dec 15 (Y−1) → Jan 1 (Y), `interval=1d`. It goes through the existing YahooSession, so it needs no key.
  - Cached in `yearEndCloses.v1`.
  - Revalidated once per trade date.
  - Refetched after any split.
- **Totals:** dollar-weighted, `Σ$ / Σ baseline$`. No TWR, because there's no transaction ledger.
  - Only USD holdings count.
  - Unpriced holdings are excluded, and the page says so.
- **Holdings shown:** every saved position, whether or not it's on the watchlist. Polling covers watchlist ∪ held symbols while the page is open.
- **Colors:** follow `invertGainLoss`.

## Worked example (illustrative sample data, in pnl.md §4.4 and the mockups)
- Total value: $57,080.65; cost: $49,657.50
- Today: +$131.20 (+0.23%)
- YTD: +$2,015.85 (+3.66%)
- Since Open: +$7,423.15 (+14.95%)

## Open questions for Zhuo
1. Menu position: P&L first (recommended), or after Edit Watchlist?
2. Non-USD holdings: is "USD totals only, with disclosure" acceptable for v0.1.9, or do you want FX conversion via Yahoo `CADUSD=X`-style quotes?
3. Should the Detail card also get a YTD cell, and should "Unrealized P&L / 浮动盈亏" be renamed "Since Open / 开仓以来" for consistency?
4. Should the sort choice persist across launches? Currently it lasts for the session only.

## Unverified in research
- Robinhood's YTD baseline and its return method beyond 1D.
- How Robinhood treats positions opened today.
- TradingView's extended-hours handling and its YTD baseline definition.
- Empty-state wording on both platforms.
