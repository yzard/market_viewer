Implement market_viewer v0.1.9 in /home/zyin/dev/market_viewer (tip f2eecf9 + agy and related design docs left uncommitted).

CRITICAL: NEVER git push. NEVER change remotes. Never print secrets. Use ./build_android.sh verify|assemble-debug|instrumented-test|screenshots; Pixel 6 API 35 Docker emulator TZ America/New_York; shut down emulators/containers you start. Prefer installed skills. Bump src/android/version.txt to 0.1.9 (versionCode 10).

NOTE: agy (gemini-4-neon-high) failed Google OAuth twice; the designer produced the round8 design docs AND the P&L design. Implement P&L yourself from docs/design/pnl.md (do not wait for agy). Keep idle frames at 0.

FIRST: commit design docs only (docs/design/**, docs/refresh.md, docs/data-sources.md as touched by designers) with message "Record v0.1.9 widget, news, chart and P&L designs". Do not push.

Then implement ALL of the following per docs/design/round8-v019.md, widgets.md, pnl.md, etc. Requirements win on conflict — note conflicts. Keep idle-frame test at 0 frames.

## Dec 7 nits
N1. Two-pane sidebar header shows timezone (美东/美东时间 zh; EST/EDT en) without clipping.
N2. Landscape edit form: Remove Position reachable above IME.
N3. Landscape add/edit: entire Save button clear of IME with ≥8dp margin; bounds tests for add and edit.

## Dec 9
1. Widget rows: symbol | session-quote side-by-side, then sparkline, then regular price block. Bigger fonts, whole rows, corner-safe. No company name on 2x2/2x4; 4x4 per agy. Tests for layout + cover/two-pane sizes.
2. On SCREEN_ON, refresh widgets. Robust dynamic receiver approach + existing WorkManager. Document battery/Doze in docs/refresh.md. Test where feasible.
3. Hide news peek panel on list (no auto-open / no bottom news strip). 
4. On app open, immediately refresh quotes in background. Yellow offline banner only when last successful quote data older than agy threshold (document; default ≥2h). Tests for fresh vs stale.
5. Detail 1D chart: swipe to earlier trade days (21:00 D-1→20:00 D). % = (currentPrice − thatDayRegularClose) / thatDayRegularClose per agy. Tests.
6. Remove Refresh now / 立即刷新 from overflow menu.
7. Overflow: Edit all positions. Watchlist remove must NOT delete position; re-add restores P&L. Tests.
8. Overflow: P&L page — IF the design's pnl.md exists and agy has not already implemented it, implement the P&L page from pnl.md (formulas, portfolio totals, empty state, zh/en). If a separate agy implement job will do P&L, still wire the menu entry and leave a clear note; prefer implementing P&L yourself from pnl.md so 0.1.9 ships complete unless files missing.

## News article crash
Reproduce on emulator if possible; capture logcat stack into ~/market_viewer_notes/v0.1.9/news-crash-stack.txt. Root cause likely CustomTabs articleTab().launchUrl. Fix: open with Intent.ACTION_VIEW + article URL (http/https only); FLAG_ACTIVITY_NEW_TASK if needed. Do not crash. Keep news panel hidden on launch; if NewsScreen still reachable via any path, taps must open browser. Unit/instrumented test that click handler fires ACTION_VIEW with the URL.

BUILD: verify, assemble-debug, instrumented-test all green; lint 0 errors. Idle frames = 0.

SHOTS ~/market_viewer_notes/v0.1.9/shots/ (<300KB) + docs/screenshots/v0.1.9/ + MANIFEST.md:
widget before/after 2x2/2x4/4x4 (+ cover/two-pane if distinct), two-pane-header-zh/en, landscape add/edit IME, list without news + without banner after open, prior-day chart %, overflow menu, edit-all-positions, P&L zh+en.

COMMITS: logical groups; leave tree clean. FINAL: tip/commits, APK path/size/versionCode/SHA-256, tests, lint, idle frames, design decisions (esp 4,5,8 + news crash cause/stack), shot list, caveats, confirm `git status -sb` shows no ahead-to-push requirement and you did NOT push, processes stopped.
