# Market Viewer 0.1.9 widget captures

Android rendered the widget views on the Pixel 6 API 35 Docker emulator in America/New_York. The Fold rows use simulated launcher dimensions. The captures use a replayed watchlist and the app’s widget renderer at 2.625 pixels per dp.

The 24 before images are byte-for-byte copies of the after images recorded at `b770ead`. The 75 after images use `47eeb7d`, version 0.1.9, code 10. All 99 PNG files are below 300,000 bytes.

## Measured rows and type

Font sizes follow the order symbol, session price, regular price, and percentage badge. During regular trading, the session column disappears. The regular column lists the three remaining sizes. Android sets these text sizes in dp. The 4×4 company name uses 9.5 dp.

| Window | Widget | Width × height (dp) | Extended fonts | Regular fonts | Rows extended / regular |
|---|---|---|---|---|---|
| Reference | 2×2 | 168 × 162 | 11 / 8.5 / 10.5 / 8 | 12.5 / 11.5 / 9 | 5 / 5 |
| Reference | 2×4 | 336 × 162 | 13.5 / 10.5 / 12 / 9.5 | 13.5 / 12 / 9.5 | 5 / 5 |
| Reference | 4×4 | 336 × 346 | 13.5 / 10.5 / 12.5 / 10 | 13.5 / 12.5 / 10 | 8 / 9 |
| Cover 5×6 | 2×2 | 132 × 140 | 8.5 / 7.5 / 8.5 / 7 | 11.5 / 11 / 8.5 | 4 / 4 |
| Cover 5×6 | 2×4 | 268 × 140 | 13.5 / 10.5 / 12 / 9.5 | 13.5 / 12 / 9.5 | 4 / 4 |
| Cover 5×6 | 4×4 | 268 × 292 | 13.5 / 10.5 / 12.5 / 10 | 13.5 / 12.5 / 10 | 7 / 7 |
| Cover 4×5 | 2×2 | 152 × 180 | 10 / 8 / 10 / 8 | 12.5 / 11.5 / 9 | 5 / 5 |
| Cover 4×5 | 2×4 | 312 × 180 | 13.5 / 10.5 / 12 / 9.5 | 13.5 / 12 / 9.5 | 5 / 5 |
| Cover 4×5 | 4×4 | 312 × 368 | 13.5 / 10.5 / 12.5 / 10 | 13.5 / 12.5 / 10 | 9 / 9 |
| Inner portrait | 2×2 | 168 × 200 | 11 / 8.5 / 10.5 / 8 | 12.5 / 11.5 / 9 | 6 / 6 |
| Inner portrait | 2×4 | 344 × 200 | 13.5 / 10.5 / 12 / 9.5 | 13.5 / 12 / 9.5 | 6 / 6 |
| Inner portrait | 4×4 | 344 × 408 | 13.5 / 10.5 / 12.5 / 10 | 13.5 / 12.5 / 10 | 10 / 10 |
| Inner landscape | 2×2 | 196 × 156 | 12.5 / 9.5 / 11.5 / 9 | 12.5 / 11.5 / 9 | 4 / 4 |
| Inner landscape | 2×4 | 396 × 156 | 13.5 / 10.5 / 12 / 9.5 | 13.5 / 12 / 9.5 | 4 / 4 |
| Inner landscape | 4×4 | 396 × 320 | 13.5 / 10.5 / 12.5 / 10 | 13.5 / 12.5 / 10 | 7 / 8 |

Each compact window gains one whole overnight ticker. The cover 4×5 and inner landscape already fit the same number of regular-hours rows at the baseline. Tests measure the bottom of the last visible row against the list boundary.

The crescent, sunrise and twilight half-disc sit immediately left of the extended price. IBKR reserves an empty session cell. SPCX has no quote in this fixture. The 132 dp cover keeps its sparkline and cents inline. At 110 dp with a five-digit price, the icon and price share a second line under the chart.

The 2×2 and 2×4 use the footer space for a ticker. Tap a ticker to open the app and refresh. The app skips duplicate full refreshes within ten seconds. The 4×4 keeps its refresh button and session caption. Periodic refresh and best-effort wake refresh apply to all sizes. An empty watchlist retains its placeholder.

## Capture index

English captures use the dark theme. Simplified Chinese captures use the light theme. The overnight fixture uses December 6, 2026 at 10:48 PM Eastern. The pre-market, regular and after-hours fixtures use December 7 at 8 AM, noon and 5 PM Eastern.

### After

| Window | Widget | Overnight EN | Overnight ZH | Pre-market EN | Pre-market ZH | After hours EN | After hours ZH | Regular EN |
|---|---|---|---|---|---|---|---|---|
| Reference | 2×2 | [PNG](after-2x2-reference-overnight-en-dark.png) | [PNG](after-2x2-reference-overnight-zh-light.png) | [PNG](after-2x2-reference-pre-en-dark.png) | [PNG](after-2x2-reference-pre-zh-light.png) | [PNG](after-2x2-reference-post-en-dark.png) | [PNG](after-2x2-reference-post-zh-light.png) | [PNG](after-2x2-reference-regular-en-dark.png) |
| Reference | 2×4 | [PNG](after-2x4-reference-overnight-en-dark.png) | [PNG](after-2x4-reference-overnight-zh-light.png) | [PNG](after-2x4-reference-pre-en-dark.png) | [PNG](after-2x4-reference-pre-zh-light.png) | [PNG](after-2x4-reference-post-en-dark.png) | [PNG](after-2x4-reference-post-zh-light.png) | [PNG](after-2x4-reference-regular-en-dark.png) |
| Reference | 4×4 | [PNG](after-4x4-reference-overnight-en-dark.png) | [PNG](after-4x4-reference-overnight-zh-light.png) | [PNG](after-4x4-reference-pre-en-dark.png) | [PNG](after-4x4-reference-pre-zh-light.png) | [PNG](after-4x4-reference-post-en-dark.png) | [PNG](after-4x4-reference-post-zh-light.png) | [PNG](after-4x4-reference-regular-en-dark.png) |
| Cover 5×6 | 2×2 | [PNG](after-2x2-cover-overnight-en-dark.png) | [PNG](after-2x2-cover-overnight-zh-light.png) | [PNG](after-2x2-cover-pre-en-dark.png) | [PNG](after-2x2-cover-pre-zh-light.png) | [PNG](after-2x2-cover-post-en-dark.png) | [PNG](after-2x2-cover-post-zh-light.png) | [PNG](after-2x2-cover-regular-en-dark.png) |
| Cover 5×6 | 2×4 | [PNG](after-2x4-cover-overnight-en-dark.png) | [PNG](after-2x4-cover-overnight-zh-light.png) | [PNG](after-2x4-cover-pre-en-dark.png) | [PNG](after-2x4-cover-pre-zh-light.png) | [PNG](after-2x4-cover-post-en-dark.png) | [PNG](after-2x4-cover-post-zh-light.png) | [PNG](after-2x4-cover-regular-en-dark.png) |
| Cover 5×6 | 4×4 | [PNG](after-4x4-cover-overnight-en-dark.png) | [PNG](after-4x4-cover-overnight-zh-light.png) | [PNG](after-4x4-cover-pre-en-dark.png) | [PNG](after-4x4-cover-pre-zh-light.png) | [PNG](after-4x4-cover-post-en-dark.png) | [PNG](after-4x4-cover-post-zh-light.png) | [PNG](after-4x4-cover-regular-en-dark.png) |
| Cover 4×5 | 2×2 | [PNG](after-2x2-cover-4x5-overnight-en-dark.png) | · | · | · | · | · | [PNG](after-2x2-cover-4x5-regular-en-dark.png) |
| Cover 4×5 | 2×4 | [PNG](after-2x4-cover-4x5-overnight-en-dark.png) | · | · | · | · | · | [PNG](after-2x4-cover-4x5-regular-en-dark.png) |
| Cover 4×5 | 4×4 | [PNG](after-4x4-cover-4x5-overnight-en-dark.png) | · | · | · | · | · | [PNG](after-4x4-cover-4x5-regular-en-dark.png) |
| Inner portrait | 2×2 | [PNG](after-2x2-inner-portrait-overnight-en-dark.png) | · | · | · | · | · | [PNG](after-2x2-inner-portrait-regular-en-dark.png) |
| Inner portrait | 2×4 | [PNG](after-2x4-inner-portrait-overnight-en-dark.png) | · | · | · | · | · | [PNG](after-2x4-inner-portrait-regular-en-dark.png) |
| Inner portrait | 4×4 | [PNG](after-4x4-inner-portrait-overnight-en-dark.png) | · | · | · | · | · | [PNG](after-4x4-inner-portrait-regular-en-dark.png) |
| Inner landscape | 2×2 | [PNG](after-2x2-inner-overnight-en-dark.png) | [PNG](after-2x2-inner-overnight-zh-light.png) | [PNG](after-2x2-inner-pre-en-dark.png) | [PNG](after-2x2-inner-pre-zh-light.png) | [PNG](after-2x2-inner-post-en-dark.png) | [PNG](after-2x2-inner-post-zh-light.png) | [PNG](after-2x2-inner-regular-en-dark.png) |
| Inner landscape | 2×4 | [PNG](after-2x4-inner-overnight-en-dark.png) | [PNG](after-2x4-inner-overnight-zh-light.png) | [PNG](after-2x4-inner-pre-en-dark.png) | [PNG](after-2x4-inner-pre-zh-light.png) | [PNG](after-2x4-inner-post-en-dark.png) | [PNG](after-2x4-inner-post-zh-light.png) | [PNG](after-2x4-inner-regular-en-dark.png) |
| Inner landscape | 4×4 | [PNG](after-4x4-inner-overnight-en-dark.png) | [PNG](after-4x4-inner-overnight-zh-light.png) | [PNG](after-4x4-inner-pre-en-dark.png) | [PNG](after-4x4-inner-pre-zh-light.png) | [PNG](after-4x4-inner-post-en-dark.png) | [PNG](after-4x4-inner-post-zh-light.png) | [PNG](after-4x4-inner-regular-en-dark.png) |

### Before

| Window | Widget | Overnight EN | Overnight ZH | Pre-market EN | After hours ZH |
|---|---|---|---|---|---|
| Reference | 2×2 | [PNG](before-2x2-reference-overnight-en-dark.png) | [PNG](before-2x2-reference-overnight-zh-light.png) | [PNG](before-2x2-reference-pre-en-dark.png) | [PNG](before-2x2-reference-post-zh-light.png) |
| Reference | 2×4 | [PNG](before-2x4-reference-overnight-en-dark.png) | [PNG](before-2x4-reference-overnight-zh-light.png) | [PNG](before-2x4-reference-pre-en-dark.png) | [PNG](before-2x4-reference-post-zh-light.png) |
| Reference | 4×4 | [PNG](before-4x4-reference-overnight-en-dark.png) | [PNG](before-4x4-reference-overnight-zh-light.png) | [PNG](before-4x4-reference-pre-en-dark.png) | [PNG](before-4x4-reference-post-zh-light.png) |
| Cover 5×6 | 2×2 | [PNG](before-2x2-cover-overnight-en-dark.png) | [PNG](before-2x2-cover-overnight-zh-light.png) | · | · |
| Cover 5×6 | 2×4 | [PNG](before-2x4-cover-overnight-en-dark.png) | [PNG](before-2x4-cover-overnight-zh-light.png) | · | · |
| Cover 5×6 | 4×4 | [PNG](before-4x4-cover-overnight-en-dark.png) | [PNG](before-4x4-cover-overnight-zh-light.png) | · | · |
| Inner landscape | 2×2 | [PNG](before-2x2-inner-overnight-en-dark.png) | [PNG](before-2x2-inner-overnight-zh-light.png) | · | · |
| Inner landscape | 2×4 | [PNG](before-2x4-inner-overnight-en-dark.png) | [PNG](before-2x4-inner-overnight-zh-light.png) | · | · |
| Inner landscape | 4×4 | [PNG](before-4x4-inner-overnight-en-dark.png) | [PNG](before-4x4-inner-overnight-zh-light.png) | · | · |

## Build and tests

All 78 unit tests and 36 connected tests passed. The separate idle and Chinese system locale tests also passed. List, Detail and P&L each rendered zero frames in an eight-second idle sample. Android lint reported 0 errors, 73 warnings.

The emulator tests cover the three icon resources, recycled rows, empty cells, chart alignment, whole rows and the 110 dp fallback. The widget host tests cover a ticker tap, foreground refresh, watchlist edits and screen-on refresh.

The debug APK is `dist/android/debug/market-viewer-0.1.9-debug.apk` (12,867,193 bytes). Its SHA-256 is `0cfbf05a83e6fb42b1612de86f9ef3d9b651eaed82f22d618aa8fc837ced1772`.

To reproduce the after captures, run `MARKET_CAPTURE_SUITES=widget-icons ./build_android.sh screenshots` from the repository root.
