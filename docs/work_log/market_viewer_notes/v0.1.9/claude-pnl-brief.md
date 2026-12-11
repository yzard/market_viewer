You are researching and DESIGNING (docs only) the Portfolio P&L page for market_viewer v0.1.9 (Android Kotlin/Compose, package info.zhuoyin.marketviewer, repo /home/zyin/dev/market_viewer, tip f2eecf9 / 0.1.8).

CRITICAL: NEVER git push or change remotes. Do NOT implement Kotlin. Write only docs/design/** and /home/zyin/market_viewer_notes/v0.1.9/claude-pnl-summary.md. Prefer installed skills.

1) Research TradingView and Robinhood portfolio/holdings P&L (total $, %, today, YTD/all-time/since open). Cite URLs. Write docs/design/pnl-research.md with comparison table + conclusions.
2) Design docs/design/pnl.md + mockups HTML/PNG (dark/light; zh+en main page). Index in docs/design/README.md. Create/update docs/design/round8-v019.md P&L section if helpful.

Zhuo requirements:
- Each ticker AND whole portfolio.
- P&L in USD and % for: since open (开仓) vs avg cost split-adjusted; YTD vs prior year-end regular close (or cost if opened this year); today (当日) = existing 0.1.6 day-P&L rule.
- Portfolio totals + weighted % (define precisely; recommend dollar-weighted).
- Menu entry "P&L" / "盈亏". Empty state. Two-pane + phone. Bilingual. Exact formulas, mark-price rules from positions.md, invertGainLoss colors.
- YTD prior year-end close: keyless source (Yahoo chart) documented; never invent.
- Mockups: pnl-overview-{dark,light}, pnl-overview-zh-dark, pnl-empty-dark. PNG <300KB via headless Chrome.

Read docs/design/positions.md, positions-research.md, language.md, design-spec.md, tokens.* first.
