Implement market_viewer v0.1.8 in /home/zyin/dev/market_viewer (local git only, tip db9f02a + agy's uncommitted v0.1.8 designs). RULES: never push, never add a remote, never print secrets/cookies/crumbs/signing keys; use ./build_android.sh (verify | assemble-debug | instrumented-test | screenshots) and the Pixel 6 API 35 Docker emulator (TZ America/New_York); shut down every emulator/container you start before finishing. Prefer installed skills (general-coding, project-structure, add-modify-codebase, code-formatting, naming-conventions, docker-build). Bump src/android/version.txt to 0.1.8 (versionCode 9).

FIRST: commit agy's design docs (docs/design/round7-v018.md and related updates/mockups) as "Record v0.1.8 idle-redraw, handoff and copy designs". Follow those docs; requirements below win on conflict — note any conflict.

DO NOT SHIP if idle still spins. Item 1 is the release gate.

1. IDLE REDRAW (MAJOR)
Root cause investigation and fix. Strong suspects from reading the 0.1.7 tree:
- `LiveStatus` in StockList.kt uses `rememberInfiniteTransition` to pulse the live dot forever while the session is active → continuous Compose invalidation ~every frame / every animation tick even when quotes are unchanged.
- ChartSkeleton / LoadingBar infinite transitions if left mounted when not loading.
- Do NOT make displayClock() tick faster than once per minute.
Fix per agy: remove continuous infinite animations from the steady-state list/detail. Prefer a static freshness indicator, or a one-shot pulse only when a successful tick lands. When a poll tick is a no-op / quotes unchanged and no loading UI is showing, the UI must not recompose or redraw continuously.
Evidence required in the release notes and ~/market_viewer_notes/v0.1.8/:
- Measured before/after on the emulator (and document method): e.g. adb shell dumpsys gfxinfo / framestats, or Compose recomposition counts / profiler, or a unit/instrumented test that fails if an infinite transition is composed in steady state. Target: idle CPU/frame rate near zero continuous paints (comparable to 0.1.5), not ~50 fps.
- A JVM or Compose test that steady-state LiveStatus / list does not start an InfiniteTransition, and/or that a no-op tick does not schedule continuous frames.
Probe first with a short read-only measurement if helpful, then fix, then re-measure.

2. OVERNIGHT→PRE HANDOFF
Stabilize Nasdaq 3:55–4:00 and Arca→4:00 handoff per agy (docs/design/round7-v018.md + market-schedule.md).
- Once overnight has produced a valid print, do not flicker back to missing-overnight / “暂无夜盘成交” during the handoff window.
- Hold last valid overnight print through Nasdaq 3:55–4:00 (or agy's chosen single waiting state — follow agy).
- At/after 4:00 until first pre print: one stable waiting-for-pre-market state (agy copy); no alternating with overnight-missing.
- Arca may still print overnight until 4:00.
- Fix `activePrint` / quote merge so list rows, detail, and widgets do not jump.
- Tests with injected clock: Nasdaq at 3:54 (show overnight), 3:56 (stable — held print or waiting per agy, no flicker across repeated polls), 4:00:03 (waiting-pre), 4:00:36 with pre print (show pre). Also an Arca ticker through 3:59. Cover the Chinese “暂无夜盘成交” / waiting strings.

3. CHINESE TIMEZONE
Replace GMT-05:00 / GMT-04:00 in zh UI with agy's wording (e.g. 美东时间). Cover EST and EDT. English keeps EST/EDT. Update any `z` pattern formatters used in list/detail headers (DayChart already has a 美东 special case — make headers consistent). Tests for zh EST and zh EDT labels.

4. EDIT WATCHLIST POLLING
`MainActivity` currently has `watching = !edit && (page == "Stocks" || searchDetail != null)`, which stops ForegroundPoller during edit and eventually surfaces “行情延迟·重试中”. Keep foreground polling running while Edit Watchlist is open. Do not treat edit as leaving the market screen. Test: with edit open, poller still fetches / status does not go delayed solely due to edit.

5. COPY “trading day”
Standardize English on “trading day” (not bare “day”) for list header and all widget footers. Unify Chinese if inconsistent. Tests for the chosen strings.

6. POSITION FORM KEYBOARD
In landscape (and Dialog host on wide windows), keep Save reachable when the IME is open — scroll, imePadding/windowInsets on the Dialog/ModalBottomSheet host, sticky Save, or bring-into-view. Instrumented or UI test if feasible; otherwise a clear layout fix plus a landscape shot with IME up showing Save visible/reachable.

BUILD: ./build_android.sh verify, assemble-debug, instrumented-test — all green; lint 0 errors. Report JVM, instrumented, lint error/warning counts.

SHOTS to ~/market_viewer_notes/v0.1.8/shots/ (<300 KB each) + docs/screenshots/v0.1.8/ + MANIFEST.md (ET times, method, fixture/clock notes):
- handoff-nasdaq-355-dark.png, handoff-nasdaq-400-waiting-dark.png, handoff-pre-print-dark.png (injected clock)
- header-zh-timezone-dark.png (shows 美东时间 or agy's label, not GMT-05:00)
- edit-watchlist-live-dark.png (edit open, live status not stuck delayed)
- position-form-landscape-ime-dark.png (Save reachable with keyboard)
- idle-redraw-evidence.md (and any PNG/table of before/after gfxinfo or recomposition counts)
- settings or other shots only if UI changed

COMMITS: logical (designs; idle redraw; handoff; copy/timezone/edit/keyboard; release+shots). Leave working tree clean.
FINAL MESSAGE: idle-redraw root cause + measured before/after; handoff and copy design decisions; commits; test counts; lint; APK path/size/SHA-256/versionCode for dist/android/debug/market-viewer-0.1.8-debug.apk; shot list; caveats; confirmation no remote/no push and emulators stopped.
