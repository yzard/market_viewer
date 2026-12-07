# Market Viewer 0.1.5 capture manifest

## Round 4b chart amendment

Version 0.1.5 (code 6) now publishes Yahoo history immediately. The first usable Nasdaq response adds the overnight line while the second request continues.

| Nasdaq condition | Before, Pixel 6 (ms) | After, Pixel 6 (ms) | After, unfolded foldable (ms) |
| --- | ---: | ---: | ---: |
| Immediate replay | 145–289 | 70–215 | 69–220 |
| 2,000 ms added per Nasdaq response | 4,017–4,315 | 56–200 | 65–227 |
| Both Nasdaq connections blocked | 20,103–20,246 | 59–203 | 62–209 |
| Live NVDA overnight | 4,724–5,918 | 73–236 | 31–176 |

Times bound the first screenshot with chart pixels after parsed Yahoo history returned. The baseline and final Pixel 6 runs used the same display size, density and replay. Both blocked connections timed out after the base chart appeared. The live runs reached both providers.

An earlier fold run recorded upper bounds of 1,109 and 1,252 ms during device testing. That probe did not enforce landscape orientation. The table uses the final APK with a fixed, measured landscape window.

The unfolded landscape chart measured 248 dp at 2200 × 1768 and 320 dpi. At 2448 × 1848 it measured 194, 185 and 176 dp at 420, 440 and 460 dpi. The statistics header and first row fit without scrolling in all four cases. Complete row counts were 5, 5, 4 and 3.

The 2160 × 1080 landscape phone showed all eight rows beside a 160 dp chart. The 1800 × 750 window showed five of eight beside the same chart. The portrait skeleton occupied 241 dp while the test held Yahoo.

| Full-screen capture | Dimensions (px) | Evidence |
| --- | --- | --- |
| [Unfolded landscape, dark](chart/landscape-two-pane-stats-visible-dark.png) | 2200 × 1768 | Header and all five paired rows |
| [Unfolded landscape, light](chart/landscape-two-pane-stats-visible-light.png) | 2200 × 1768 | Same layout and zero scroll |
| [Single-pane landscape, dark](chart/landscape-single-pane-stats-dark.png) | 2160 × 1080 | Header and eight individual rows |
| [Cold chart skeleton, dark](chart/chart-skeleton-dark.png) | 1080 × 2343 | Held Yahoo response, cached price and regular-session statistics |

The captures use the December 4 NVDA replay, a fixture extended-hours quote and the saved watchlist. The Docker build passed 61 JVM tests and 24 instrumented tests, with zero skipped. Android lint reported zero errors and 43 warnings. The final debug APK is `dist/android/debug/market-viewer-0.1.5-debug.apk` (12,301,919 bytes). SHA-256 is `fdc78b3e2d49a4e0421fc0a1a8050877c661959763a3af2575c41187327dfd76`.

The timing report gives capture bounds and the exploratory cold-start outliers. [Full measurements](../../round4b-chart-timing.md)

## Capture method

The before shots use the existing 0.1.4 debug APK at commit `68c8e28` (version code 5). The capture installed this file directly. Its SHA-256 is `9abcb3519f46a2d33a7fb45419a8e6aa7638c51bfc6132f169c190adfc64e652`.

The after shots use the exported 0.1.5 debug APK (version code 6). Both emulators ran Android 15, API 35, in Docker with KVM. Each emulator upgraded from the previous APK.

The Pixel 6 used Pixel Launcher at 1080 × 2400 px and 420 dpi. The existing `ScreenshotCapture.launcherWidgets` harness pinned each provider on an empty launcher page. The source PNGs include the entire display. The widget comparisons crop the same launcher region on both sides.

The runs used the previous release’s December 6 quote cache and the Manual refresh interval. The overnight device clock started at 10:48 PM EST on December 6, 2026. The regular-session replay started at noon EST on December 7. Market values in the shots describe the saved data. The foldable app loaded its detail chart through the normal activity.

## Widget measurements

A full row includes both text columns and its divider. The row heights below exclude the 0.5 dp divider. Android rounds cumulative row boundaries to pixels. The tests measured complete rendered rows, including their dividers, at 160 and 480 dpi.

| Row | Content height | Complete row at mdpi | Complete row at xxhdpi |
| --- | ---: | ---: | ---: |
| Small or medium, extended | 33 dp | 33–34 px | 100–101 px |
| Small or medium, regular | 35 dp | 35–36 px | 106–107 px |
| Small or medium below 152 dp tall, either session | 32 dp | 32–33 px | 97–98 px |
| Large, either session | 37 dp | 37–38 px | 112–113 px |

### Pinned Pixel Launcher widgets

| Size | Cell (dp) | 0.1.4 overnight rows and pitch | 0.1.5 overnight rows and pitch | 0.1.5 regular rows and pitch |
| --- | --- | --- | --- | --- |
| 2x2 | 172 × 224 | 3 at 163 px | 5 full + 76 px peek at 88 px | 6 full at 93–94 px |
| 2x4 | 360 × 224 | 3 at 165 px | 5 full + 76 px peek at 88 px | 6 full at 93–94 px |
| 4x4 | 360 × 464 | 6 at 173 px | 10 full + 85 px peek at 98–99 px | 11 full at 98–99 px |

The before pitches come from the divider positions in the saved PNGs. The after measurements come from the bounds of the actual launcher list and its child rows. The small widget uses a session glyph beside the ticker. The medium and large widgets show the extended quote on the second line.

### Reference and Fold cell budgets

Each pair gives full rows for extended / regular sessions. Device tests inflated the reference and tight-cover cells at both densities. The remaining Fold counts use the available height after padding, header, caption and dividers. These are One UI size estimates.

| Cell profile | Small (dp) | Rows | Medium (dp) | Rows | Large (dp) | Rows |
| --- | --- | --- | --- | --- | --- | --- |
| Design reference | 168 × 162 | 4 / 4 | 336 × 162 | 4 / 4 | 336 × 346 | 7 + peek / 8 |
| Cover, 5 × 6 | 132 × 140 | 3 + peek / 4 | 268 × 140 | 3 + peek / 4 | 268 × 292 | 6 / 6 |
| Cover, 4 × 5 | 152 × 180 | 4 / 4 + peek | 312 × 180 | 4 / 4 + peek | 312 × 368 | 8 / 8 |
| Inner portrait | 168 × 200 | 5 / 5 | 344 × 200 | 5 / 5 | 344 × 408 | 9 / 9 |
| Inner landscape | 196 × 156 | 3 + peek / 4 | 396 × 156 | 3 + peek / 4 | 396 × 320 | 7 / 7 |

At 180 dp tall, the design table predicts five full regular rows. The specified padding leaves 169 dp. Five 35 dp rows with four dividers need 177 dp. The implementation keeps the specified row height and shows part of the fifth row.

## Reorder and two-pane checks

More → Edit Watchlist opens the editor. Drag a handle, long-press a row, or use its accessibility actions. Dropping commits the move. The minus button removes the row. Undo restores its position and cached quote. Done or Back closes the editor. Search appends a new symbol. The ordered DataStore watchlist supplies both the list and every widget factory. Changes notify each pinned collection through `notifyAppWidgetViewDataChanged`.

The capture dragged NVDA from fourth to first, force-stopped the app and opened it again. Both the app and the pinned large widget showed NVDA, VOO, QQQ and IBKR. The test suite also covers Undo, Search append, reopening the DataStore and updates to a bound widget host.

An activity window below 600 dp wide or 480 dp tall uses one pane. At 600–839 dp, an absent, flat or half-open folding feature permits two panes. At 840 dp and above, the height guard still applies. Sidebar widths are 264, 304, 324 and 360 dp at 600, 700, 840 and 1024 dp. A separating vertical hinge can align the divider. Both portrait and landscape use the same rules.

The foldable AVD used the SDK profile `7.6in Foldable` with its hinge sensor. The shell issued `adb emu fold` and `adb emu unfold`. The device reported CLOSED and OPENED. This headless profile kept the inner framebuffer when closed. The capture paired CLOSED with an 884 × 2200 px window override. OPENED used the native 1768 × 2208 px screen. A 320 dpi density produced 442 × 1100 dp on the cover and 884 × 1104 dp inside. Rotation produced 1104 × 884 dp.

The sequence opened NVDA on the cover, unfolded, edited the sidebar, removed NVDA and used Undo. The right pane advanced to SPCX and then returned to NVDA. The run rotated the open display, tested light and dark themes, folded back to full-screen NVDA and unfolded again. A separate device test retained the selected 1M chart range through window changes. A scroll test used an 884 × 1600 px cover window. The GOOG row occupied y = 720–868 px before opening detail and after unfolding, folding and returning to the list. A cold start restored NVDA on the inner screen. Closing Search preserved NVDA. Both panes also remained visible in the emulator’s HALF_OPENED state. Samsung One UI, a physical hinge and Samsung font-size step 5/8 were outside the test environment.

## Capture times

All times use EST. The device time column uses the replay clock. The file time column gives the host write time on December 7, 2026. The harness exports each widget batch after capture.

| Full-screen PNG | Dimensions (px) | Device date and time | Host write time |
| --- | --- | --- | --- |
| [before/list-dark.png](before/list-dark.png) | 1080 × 2400 | Dec 06 22:48:02 | 00:43:30 |
| [before/widget-2x2-dark.png](before/widget-2x2-dark.png) | 1080 × 2400 | Dec 06 22:48:16 | 00:43:58 |
| [before/widget-2x4-dark.png](before/widget-2x4-dark.png) | 1080 × 2400 | Dec 06 22:48:23 | 00:43:58 |
| [before/widget-4x4-dark.png](before/widget-4x4-dark.png) | 1080 × 2400 | Dec 06 22:48:30 | 00:43:58 |
| [after/cover-single-pane-dark.png](after/cover-single-pane-dark.png) | 884 × 2200 | Dec 06 22:48:07 | 01:06:17 |
| [after/fold-continuity-cover-detail-dark.png](after/fold-continuity-cover-detail-dark.png) | 884 × 2200 | Dec 06 22:49:20 | 01:07:30 |
| [after/fold-unfold-continuity-dark.png](after/fold-unfold-continuity-dark.png) | 1768 × 2208 | Dec 06 22:49:29 | 01:07:39 |
| [after/list-after-reorder-dark.png](after/list-after-reorder-dark.png) | 1080 × 2400 | Dec 06 22:48:22 | 01:06:38 |
| [after/list-dark.png](after/list-dark.png) | 1080 × 2400 | Dec 06 22:48:02 | 01:05:46 |
| [after/list-edit-dark.png](after/list-edit-dark.png) | 1080 × 2400 | Dec 06 22:48:11 | 01:06:27 |
| [after/list-edit-menu-dark.png](after/list-edit-menu-dark.png) | 1080 × 2400 | Dec 06 22:48:06 | 01:06:22 |
| [after/two-pane-edit-dark.png](after/two-pane-edit-dark.png) | 1768 × 2208 | Dec 06 22:48:32 | 01:06:42 |
| [after/two-pane-inner-landscape-dark.png](after/two-pane-inner-landscape-dark.png) | 2208 × 1768 | Dec 06 22:48:48 | 01:06:58 |
| [after/two-pane-inner-landscape-light.png](after/two-pane-inner-landscape-light.png) | 2208 × 1768 | Dec 06 22:48:59 | 01:07:09 |
| [after/two-pane-inner-portrait-dark.png](after/two-pane-inner-portrait-dark.png) | 1768 × 2208 | Dec 06 22:48:23 | 01:06:33 |
| [after/two-pane-inner-portrait-light.png](after/two-pane-inner-portrait-light.png) | 1768 × 2208 | Dec 06 22:49:04 | 01:07:14 |
| [after/widget-2x2-dark.png](after/widget-2x2-dark.png) | 1080 × 2400 | Dec 06 22:48:11 | 01:06:16 |
| [after/widget-2x2-light.png](after/widget-2x2-light.png) | 1080 × 2400 | Dec 06 22:48:13 | 01:06:16 |
| [after/widget-2x2-regular-dark.png](after/widget-2x2-regular-dark.png) | 1080 × 2400 | Dec 07 12:00:10 | 01:07:14 |
| [after/widget-2x4-dark.png](after/widget-2x4-dark.png) | 1080 × 2400 | Dec 06 22:48:20 | 01:06:16 |
| [after/widget-2x4-light.png](after/widget-2x4-light.png) | 1080 × 2400 | Dec 06 22:48:22 | 01:06:16 |
| [after/widget-2x4-regular-dark.png](after/widget-2x4-regular-dark.png) | 1080 × 2400 | Dec 07 12:00:19 | 01:07:14 |
| [after/widget-4x4-dark.png](after/widget-4x4-dark.png) | 1080 × 2400 | Dec 06 22:48:30 | 01:06:16 |
| [after/widget-4x4-light.png](after/widget-4x4-light.png) | 1080 × 2400 | Dec 06 22:48:31 | 01:06:16 |
| [after/widget-4x4-regular-dark.png](after/widget-4x4-regular-dark.png) | 1080 × 2400 | Dec 07 12:00:28 | 01:07:14 |
| [after/widget-4x4-reordered-dark.png](after/widget-4x4-reordered-dark.png) | 1080 × 2400 | Dec 06 22:48:27 | 01:06:43 |

## Original 0.1.5 build and test results

The Docker entrypoint passed `verify`, `assemble-debug` and `instrumented-test`. Gradle reported 59 passing JVM tests and 20 passing device tests with zero skipped. Android lint reported zero errors and 43 warnings.

The debug APK is `dist/android/debug/market-viewer-0.1.5-debug.apk` (12,278,114 bytes). SHA-256: `f041d102a4aae00b61ec6d5a73b9466070209d9def4d6e6630000bf6af5990bf`. Both installed base APK hashes matched the exported APK. The Pixel reboot also restored the NVDA, VOO, QQQ and IBKR order.

The [comparison directory](compare/) contains the three matched widget crops and the design comparisons for list editing and both inner orientations. The edit mockup shows a lifted row. The device image shows the editor at rest.
