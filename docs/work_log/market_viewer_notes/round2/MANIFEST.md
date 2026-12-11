# Market Viewer 0.1.1 screenshots

These 20 PNGs show the full 1080 × 2400 display of a Pixel 6 emulator at 420 dpi. The Docker build uses KVM, Android 15 (API 35), Pixel Launcher, and America/New_York. The emulator uses its own status bar and navigation gesture handle.

| Screen | Dark | Light | Evidence |
| --- | --- | --- | --- |
| Watchlist | [Dark](app-list-dark.png) | [Light](app-list-light.png) | Yahoo quotes, sparklines, and the news dock |
| Settings | [Dark](app-settings-dark.png) | [Light](app-settings-light.png) | Explicit theme selection and 15-minute refresh |
| Search | [Dark](app-search-dark.png) | | Live NVDA result, membership badge, and suggested stocks |
| Business News | [Dark](app-news-dark.png) | | Expanded headline list and Chrome Custom Tabs hint |
| NVDA, 1D | [Dark](app-detail-1d-dark.png) | [Light](app-detail-1d-light.png) | Regular price, extended-hours trades, candles, and volume |
| NVDA, 1Y | [Dark](app-detail-1y-dark.png) | [Light](app-detail-1y-light.png) | Weekly candles and change over the selected year |
| Unavailable detail | [Dark](app-detail-unavailable-dark.png) | | TESTNA with disabled ranges, retry, and empty statistics |
| Unavailable list row | [Dark](app-unavailable-list-dark.png) | | TESTNA after manual add and the View action |
| Pinned 2×2 | [Dark](widget-2x2-dark.png) | [Light](widget-2x2-light.png) | Three rows, compact names, and the scroll cue |
| Pinned 2×4 | [Dark](widget-2x4-dark.png) | [Light](widget-2x4-light.png) | Three rows with wider charts |
| Pinned 4×4 | [Dark](widget-4x4-dark.png) | [Light](widget-4x4-light.png) | Six rows below the date and refresh button |
| Scrolled widgets | [4×4](widget-4x4-dark-scrolled.png) | [2×4](widget-2x4-light-scrolled.png) | Later rows on the launcher and the 2×4 refresh footer |

The normal screens use Yahoo quotes, chart history, search results, and news. TESTNA belongs to the instrumentation test application. It forces an empty quote and history. SPCX uses the normal data source. The emulator test reads the fresh defaults before selecting themes for the screenshots.

Run `./build_android.sh screenshots` to repeat the capture. The script boots a disposable emulator, clears app data, and drives the app with UI Automator. It accepts the launcher pin dialog for each widget size. A retry can reuse a live watchlist snapshot for up to 15 minutes. Range requests use the Yahoo session on the emulator. The build script shuts down the emulator after the pass.

The second copy of the PNGs is in `~/market_viewer_notes/round2/shots/`. The 12 comparison PNGs in `~/market_viewer_notes/round2/compare/` pair the design on the left with the emulator on the right. Both panels use two pixels per dp. Widget comparisons crop the launcher around the pinned card. The originals retain the full display.

See the [feature matrix](FEATURE_MATRIX.md) for actions, results, and capture limitations.
