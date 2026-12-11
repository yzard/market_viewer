You are the designer for market_viewer v0.1.9 (Android tip f2eecf9, repo /home/zyin/dev/market_viewer). Docs only under docs/design/** (+ docs/refresh.md / docs/data-sources.md if needed). Prefer installed skills. NEVER git push or change remotes. Leave uncommitted. Write ~/market_viewer_notes/v0.1.9/agy-summary.md. Create docs/design/round8-v019.md as master spec. the designer is writing pnl-research.md/pnl.md in parallel — stub P&L page body and design the menu entry only.

Read widgets.md (esp §3.5 + v0.1.7 session subtitles), two-pane.md, language.md, refresh-v016.md, positions.md, sessions.md, and Kotlin sources (StockList, StockWidget, PositionCard, MainActivity, BusinessNews, MarketApplication, MarketStore).

## Dec 7 nits
N1. Two-pane narrow sidebar list header omits timezone. Show compact 美东/美东时间 (zh) and EST/EDT (en) without clipping/crowding session chip, trading day, or live time. Prefer wrapped second line if needed. Exact strings+dp.
N2. Landscape edit-position: with keyboard up, Remove Position must be reachable above IME (scroll or sticky actions).
N3. Landscape add/edit: last ~4px of Save under keyboard. Keep WHOLE Save button clear of IME with ≥8dp margin. Spec bounds for add and edit.

## Dec 9 items
1. Widget rows 2x2/2x4/4x4: symbol + session-quote side-by-side on ONE line (symbol left, session quote right of it), then sparkline, then regular price block (price top, change% below). Full width, bigger fonts, whole rows, One UI corner-safe insets. No company name on 2x2/2x4. Decide how 4x4 company name fits; document. Cover Pixel, Fold cover, Fold inner. Exact typography/gaps/rowHeight/visible counts.
2. Screen on → refresh widgets. ACTION_SCREEN_ON is dynamic-only; pick robust approach + WorkManager backup. Document battery/Doze in docs/refresh.md.
3. Hide Business News / 财经新闻 panel that peeks/opens on every app launch. Prefer full hide of peek strip and swipe/click-to-open from list.
4. Offline banner: on open, immediately refresh quotes in background. Show yellow banner ONLY when fresh data unavailable for a long time. Threshold: recommend ≥2h since last successful quote fetch; define "fresh"; document in round8 + docs.
5. Detail chart earlier trade days: swipe left, one trade day per page (21:00 D-1 → 20:00 D). Change% = (currentPrice − thatDayClose) / thatDayClose. Document currentPrice (session mark vs regular). Page indicator/date label.
6. Remove "立即刷新"/Refresh now from three-dot menu.
7. Three-dot: Edit all positions screen. Removing ticker from watchlist must NOT delete position; re-add restores P&L. Positions keyed by symbol independent of watchlist.
8. Three-dot: open P&L page (stub to the design's pnl.md). Label P&L / 盈亏.

## News article crash (new Dec 9 11:23 PM)
Tapping a news article crashes. Fix design: open article in default browser via ACTION_VIEW with the article URL. Keep news panel hidden on launch. If news still reachable anywhere, items must open without crash. Spec safe openNews(url) helper (validate http/https, FLAG_ACTIVITY_NEW_TASK if needed, no Custom Tabs crash path unless proven safe). Note BusinessNews.kt currently tries CustomTabs then ACTION_VIEW — Custom Tabs may be the crash.

Mockups PNG <300KB: widget-*-sidebyside-overnight dark/light; two-pane-header-zh/en-dark; position-edit/add-landscape-ime-dark; list-no-news-dark; list-offline-banner-stale-dark; detail-prior-day-dark; menu-overflow-dark; edit-all-positions-dark.

Update widgets.md, language.md, refresh docs, README.md.
