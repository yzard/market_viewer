You are the IMPLEMENTER (agy, model gemini-4-neon-high) for Android app market_viewer (repo /home/zyin/dev/market_viewer, Kotlin + Jetpack Compose). Round 8i addendum: price refresh must not navigate / must not pull the user back to the stock detail page. Base: local tip 378c080 (round 8i split handling, local only, 29 ahead of origin). Keep version 0.1.9 (versionCode 10). LOCAL ONLY: do not push, do not add remotes. Do not kill the pre-existing interactive agy pid 215925. Make sure every emulator/container/process you start exits. Use your installed skills where helpful. Never read, modify or reset Zhuo's real holdings or real app data on any device; emulator/test fixtures only.

Bug report (Zhuo, 12/10 ~8:2x AM ET): 「实时价格更新会把我在任何页面（例如编辑仓位、看总体盈利）拉回到个股实时价格的页面，如果页面在更新但不是当前的 focus，那么应该在后台更新，而不是把我强行拉回到个股的看盘」.
Requirement: price refresh (scheduled/live) must only update data and state; it must never trigger navigation or rebuild the back stack. On 编辑持仓, P&L 持仓明细, or any other page, keep the same page, the same scroll position, and any in-progress edits.

Design spec by Claude Code (read fully and follow; if something is infeasible or contradictory, choose the closest robust option and document why in your final message):
- docs/design/round8i-refresh-navigation.md (currently untracked in the repo; copied from ~/market_viewer_notes/v0.1.9-splits/claude-refresh-nav-design.md)

Summary of the design: root cause is touch pass-through, not refresh navigation: the P&L / 编辑持仓 covered card (MainActivity.kt:281, PortfolioScreen.kt:77) lacks the pointerInput(Unit) {} blocker that Settings/Search/detail have, so on the cover a tap on static/empty parts reaches the invisible scrim -> closePage(); on the inner screen it reaches the hidden detail. Second issue: P&L rows re-sort live and non-row LazyColumn items are unkeyed, so scroll/row positions move on refresh.
Fixes: F1 pointerInput(Unit) {} blocker on the covered card container and PortfolioScreen root. F2 stable keys for P&L non-row items, hoisted list state, fillMaxSize on the P&L LazyColumn. F3 freeze P&L row order while the page is open (re-sort on sort change, holdings change, null<->non-null sort value, explicit refresh, reopen) - this is marked "default pending confirmation" (design Q1); implement it as designed, do not change the policy.

Step 0 (verification before implementing): on the emulator with the CURRENT code (378c080), reproduce Repro A (tap on static/empty areas of 盈亏 and 编辑持仓, cover and inner) and Repro B (several refreshes alone, no touch). Report whether Repro A jumps back, and whether Repro B alone ever navigates. Capture a "before" screenshot for the tap-through if it reproduces: nav-r8i-pnl-tap-empty-before-cover-zh.png (and inner if easy). If the design's root cause is NOT confirmed by your repro, still implement F1/F2 (harmless hardening) but say so clearly and report what you found.

Tasks:
1. Implement F1, F2, F3 per design.
2. Unit tests U1-U3; instrumented RefreshNavigationDeviceTest N1-N5 (cover/inner x zh/en where specified): stay on 编辑持仓 and on the P&L page, trigger several refreshes (app.refresh() plus real poll cycles with a ticking clock and price-swapping fake quotes), assert still on the original page, scroll/row positions kept, in-progress input (123.4) + focus + draft row preserved, taps on static areas do nothing, inner Settings/Search dialogs still close on outside tap. Test fake MarketData must keep splits = emptyList(); lots fixtures must set basisDate.
3. Build + tests: ./build_android.sh verify, assemble-debug, instrumented-test (Pixel 6 API 35 Docker emulator, America/New_York) must be green; lint 0 errors; idle frames reported. Rebuild dist/android/debug/market-viewer-0.1.9-debug.apk and report size + SHA-256.
4. Screenshots (design section 4; each PNG < 300 KB): nav-r8i-pnl-before-refresh-*, nav-r8i-pnl-after-refresh-*, nav-r8i-pnl-after-tap-empty-*, nav-r8i-edit-after-refresh-* (cover/inner x zh/en), optional before tap-through. New capture suite branch MARKET_CAPTURE_SUITES=round8i-nav in docker/capture_release.sh (separate block; keep existing round8i block). Output to ~/market_viewer_notes/v0.1.9-splits/ and docs/screenshots/v0.1.9-splits/ with MANIFEST updated.

Commits (separate, local, English imperative):
1. Design doc docs/design/round8i-refresh-navigation.md.
2. Implementation + tests.
3. Screenshots/evidence.

Final message (English): tip + commits; APK size + SHA-256; unit/connected/lint/idle results; repro results (A and B, before fix); root cause confirmation; code changes file:line; shot list with what each shows; deviations; caveats/open questions; git status -sb; confirm nothing pushed; processes (remaining claude/agy/codex/emulator/docker you started; pid 215925 untouched).

