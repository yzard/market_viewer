# Emulator screenshots

These 14 full-display PNGs show Market Viewer and its three Android widgets on December 6, 2026. The device used the Pixel 6 hardware profile, Android 15 (API 35), the Google APIs x86_64 image, and Pixel Launcher. The display measured 1080 × 2400 pixels at 420 dpi. Docker ran the headless emulator with KVM. Android used `America/New_York` for `persist.sys.timezone`.

The app fetched all 11 quotes and 15 market articles from Yahoo at 7:21 p.m. Eastern. The capture reused that emulator snapshot during layout corrections. Each quote contains 79 five-minute observations. All 11 closing prices were below their previous closes. SPCX returned a price. The search screen used a separate live NVDA search. Settings show the selected 15-minute interval.

| File | View | Capture method | Theme | Data |
| --- | --- | --- | --- | --- |
| [app-list-dark.png](app-list-dark.png) | Watchlist with intraday charts and docked news | MainActivity | Dark | Saved live Yahoo charts |
| [app-list-light.png](app-list-light.png) | Same watchlist after the theme change | MainActivity | Light | Saved live Yahoo charts |
| [app-settings-dark.png](app-settings-dark.png) | Refresh interval, colors, and selected dark theme | App settings | Dark | App preferences |
| [app-settings-light.png](app-settings-light.png) | The light option selected in settings | App settings | Light | App preferences |
| [app-search-dark.png](app-search-dark.png) | NVDA results with add controls and keyboard | App search | Dark | Live Yahoo search |
| [app-news-dark.png](app-news-dark.png) | Expanded news sheet, filters, headlines, and thumbnails | App news sheet | Dark | Saved live Yahoo news and charts |
| [widget-2x2-dark.png](widget-2x2-dark.png) | Compact watchlist at the top | Pinned Pixel Launcher widget | Dark | Saved live Yahoo charts |
| [widget-2x2-light.png](widget-2x2-light.png) | Compact watchlist at the top | Pinned Pixel Launcher widget | Light | Saved live Yahoo charts |
| [widget-2x4-dark.png](widget-2x4-dark.png) | Four-column, two-row widget at the top | Pinned Pixel Launcher widget | Dark | Saved live Yahoo charts |
| [widget-2x4-light.png](widget-2x4-light.png) | Same widget before the swipe | Pinned Pixel Launcher widget | Light | Saved live Yahoo charts |
| [widget-2x4-light-scrolled.png](widget-2x4-light-scrolled.png) | Later tickers and the refresh footer after scrolling | Pinned Pixel Launcher widget | Light | Saved live Yahoo charts |
| [widget-4x4-dark.png](widget-4x4-dark.png) | Dated header and first tickers before the swipe | Pinned Pixel Launcher widget | Dark | Saved live Yahoo charts |
| [widget-4x4-dark-scrolled.png](widget-4x4-dark-scrolled.png) | Same header with later tickers through TSLA | Pinned Pixel Launcher widget | Dark | Saved live Yahoo charts |
| [widget-4x4-light.png](widget-4x4-light.png) | Large widget at the top of the watchlist | Pinned Pixel Launcher widget | Light | Saved live Yahoo charts |

## Repeat the capture

From the repository root on a Linux host with Docker and `/dev/kvm`, run the following command.

```sh
./build_android.sh screenshots
```

The command boots a disposable emulator and installs the debug APK and its instrumentation. Instrumentation drives the UI from a test process. It stores an initial dark theme in the app's DataStore and switches to light through Settings. The capture disables the emulator's Pixel 6 System UI overlay to show the full status clock.

For each widget size, UI Automator clears the disposable launcher's workspace and opens the debug preview activity. It taps Pin, accepts Android's add dialog, and navigates to the pinned widget on the home screen. The app supplies widget rows through its normal RemoteViews service. DataStore selects the widget theme. UI Automator swipes inside the widget list and checks that the visible tickers change. Android captures the full display for each PNG.

Capture retries can reuse `build/android/screenshot-market.json` for up to 15 minutes. The file contains the market snapshot. Later captures fetch fresh data and can show different prices, headlines, or search results. The normal instrumented test suite runs separately with the emulator network disabled.
