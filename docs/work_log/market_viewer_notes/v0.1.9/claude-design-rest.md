You are designing the REMAINING market_viewer v0.1.9 items (NOT the P&L page body — already in docs/design/pnl.md). Repo /home/zyin/dev/market_viewer tip f2eecf9.

CRITICAL: NEVER git push or change remotes. Docs only under docs/design/** (+ docs/refresh.md / docs/data-sources.md). Leave uncommitted. Prefer installed skills. Write ~/market_viewer_notes/v0.1.9/claude-rest-summary.md when done.

agy (gemini) is unavailable (OAuth timeout), so you own this design pass. Expand docs/design/round8-v019.md with sections for all items below (keep the existing P&L section). Update widgets.md, language.md, refresh docs, README as needed. Mockups HTML+PNG <300KB via headless Chrome.

Read existing design docs and Kotlin (StockList, StockWidget, PositionCard, MainActivity, BusinessNews, MarketApplication, MarketStore, MarketSchedule).

## Dec 7 nits
N1. Two-pane narrow sidebar list header omits timezone. Show compact 美东/美东时间 (zh) and EST/EDT (en) without clipping. Prefer wrapped second line. Exact strings+dp.
N2. Landscape edit-position: Remove Position reachable above IME.
N3. Landscape add/edit: entire Save clear of IME with ≥8dp margin. Spec bounds tests.

## Dec 9 items 1–7 + news crash
1. Widget rows 2x2/2x4/4x4: symbol | session-quote side-by-side same line, then sparkline, then regular price block. Bigger fonts, whole rows, corner-safe. No company name on 2x2/2x4; decide 4x4 company name. Cover Pixel/Fold cover/inner.
2. SCREEN_ON refreshes widgets; ACTION_SCREEN_ON is dynamic-only; robust approach + WorkManager; battery/Doze in docs/refresh.md.
3. Hide Business News peek/auto-open on launch completely.
4. On open, refresh quotes immediately. Yellow offline banner ONLY when last successful quote data older than threshold (recommend ≥2h). Define fresh; document.
5. Detail chart swipe to earlier trade days (21:00 D-1→20:00 D). %=(currentPrice−thatDayRegularClose)/thatDayRegularClose. Document currentPrice. Page indicator.
6. Remove Refresh now from overflow menu.
7. Overflow: Edit all positions. Watchlist remove must NOT delete position; re-add restores P&L.
8. Overflow menu entry for P&L (already specified in pnl.md) — just confirm order with pnl.md P1.
9. NEWS CRASH: tapping article crashes (BusinessNews uses CustomTabs launchUrl). Spec openNews(url) via ACTION_VIEW http/https only; keep panel hidden; if NewsScreen reachable, must not crash.

Mockups: widget-2x2/2x4/4x4-sidebyside-overnight dark/light; two-pane-header-zh/en-dark; position-edit/add-landscape-ime-dark; list-no-news-dark; list-offline-banner-stale-dark; detail-prior-day-dark; menu-overflow-dark; edit-all-positions-dark.
