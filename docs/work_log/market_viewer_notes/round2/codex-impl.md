You are the implementer for /home/zyin/dev/market_viewer (local git, branch main, tip 3e09e4a; NEVER add a remote, NEVER push; never print secrets). Prefer installed skills (general-coding, project-structure, add-modify-codebase, code-formatting, naming-conventions, docker-build). Build via ./build_android.sh (Docker, Pixel/API 35 emulator with /dev/kvm). Design source of truth:

- docs/design/round2-conformance.md (Sections 1–5 PLUS Section 6 Stock Detail) — PRIMARY checklist
- docs/design/detail.md, design-spec.md, tokens.md/json, widgets.md
- docs/design/mockups/png/ (including the new detail-*.png)

Bump version to 0.1.1 in the version file.

## A. Fix Round-2 gaps (from round2-conformance.md §1–5)
1. Widgets: visible rows 3 / 3 / 6 for 2x2 / 2x4 / 4x4. Restore design row heights, typography, padding; keep vertical scrolling. Match scroll indicator if RemoteViews allows; if not, document why and use the FrameLayout pill fallback from the checklist. Fix 2x2 company-name truncation/spacing.
2. Unavailable quote: dashed sparkline, em dash price, neutral N/A capsule (em dash instead of capsule on narrow 2x2). App + widgets. Unit test(s) with a fixture symbol (SPCX currently returns live data). Capture a screenshot with a debug/test fixture symbol forced unavailable.
3. Search: Suggested section (exact tickers + exchange/type tags from the checklist), "Unlisted symbol?" manual-add hint, "Added <SYMBOL> to your watchlist" snackbar with View action (4000ms). Tapping a search result opens Stock Detail (not only add).
4. News: Chrome Custom Tabs themed to app colors (toolbar, secondary toolbar, nav bar, divider per theme). Footer hint "Tap any headline to read in Chrome Custom Tabs". Verify real CCT launch in an instrumented/UI Automator step if feasible, otherwise assert Intent extras.
5. Typography/spacing of list, settings, news sheet vs mockups. Settings defaults on FRESH install / cleared data: theme Follow System, refresh 15 minutes. Add a unit test that asserts the defaults, and verify with a clean install in the emulator pass.

## B. Stock Detail + Candlestick (from detail.md / §6)
1. Tapping a watchlist row OR a search result opens Stock Detail.
2. Candlestick (K-line) chart with range chips 1D / 1W / 1M / 3M / 1Y / 5Y using the Yahoo range/interval mapping in detail.md (session/crumb already exists). Large bold price, colored % and absolute change, company name, ticker, chart chrome. Green/red candles honor invert-gain-loss. After-hours / market-closed / unavailable states per design. Add/Remove Watchlist affordance. Back navigation preserves list/search state.
3. Chart library: prefer a Compose Canvas custom candlestick renderer matching the design tokens (no heavy third-party chart SDK unless truly needed; if you pick one, justify and keep APK lean). Unit-test the OHLCV parser and range mapping.
4. Update docs/data-sources.md with the range/interval table.

## C. Full emulator feature pass (Pixel 6 API 35, America/New_York)
Not just happy-path screenshots. Exercise and record PASS/FAIL in docs/screenshots/FEATURE_MATRIX.md (and ~/market_viewer_notes/round2/FEATURE_MATRIX.md):
- Watchlist: scroll, pull-to-refresh, add, remove/edit
- Settings: every refresh interval selectable; invert colors toggles and applies; light / dark / follow system each apply immediately to app AND widgets; defaults after clear-data
- Search: find ticker, open detail, add to watchlist, Suggested, manual-add, snackbar View
- Stock detail: candlestick at 1D and at least one longer range (1Y or 3M); after selecting each chip the chart updates; Add/Remove watchlist; unavailable path
- News: expand sheet, open an article (Custom Tab if Chrome present on emulator, else Intent verified)
- Widgets: pin 2x2, 2x4, 4x4; visible row counts 3/3/6; vertical scroll; refresh affordance
Any failure must be listed, not only the ones you fixed.

## D. Screenshots
Recapture into BOTH docs/screenshots/ AND ~/market_viewer_notes/round2/shots/ with ASCII names:
- app-list-dark.png, app-list-light.png
- app-settings-dark.png, app-settings-light.png
- app-search-dark.png, app-news-dark.png
- app-detail-1d-dark.png, app-detail-1d-light.png
- app-detail-1y-dark.png, app-detail-1y-light.png (or 3m)
- app-detail-unavailable-dark.png (fixture)
- app-unavailable-list-dark.png (list row forced N/A)
- widget-2x2-dark.png, widget-2x2-light.png
- widget-2x4-dark.png, widget-2x4-light.png, widget-2x4-light-scrolled.png
- widget-4x4-dark.png, widget-4x4-light.png, widget-4x4-dark-scrolled.png
Also produce side-by-side comparison PNGs (agy mockup | new implementation) under ~/market_viewer_notes/round2/compare/:
- compare-list-dark.png, compare-list-light.png
- compare-settings-dark.png, compare-settings-light.png
- compare-widget-2x2-dark.png, compare-widget-2x4-dark.png, compare-widget-4x4-dark.png (and light equivalents if easy)
- compare-detail-1d-dark.png, compare-detail-1y-dark.png
Use ImageMagick convert/+append or similar. Update docs/screenshots/MANIFEST.md. Extend ./build_android.sh screenshots if needed. Shut the emulator down when finished.

## E. Tests + commit
Run ./build_android.sh verify, assemble-debug, instrumented-test (and the feature/screenshot capture). All must pass or you must fix. Commit locally with clear messages. Leave no containers/emulators/background processes.

Final report: commit SHA(s), JVM/lint/instrumented counts, APK path/size/sha256, shot paths, per-item status for gaps 1–5 and detail, FEATURE_MATRIX summary, any design item you could not match and why.
