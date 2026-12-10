# Market Viewer

Market Viewer is an Android watchlist with Yahoo Finance quotes, ticker search, and portfolio P&L. US stocks and ETFs use a venue-specific 23/5 schedule. Overnight quotes can come from Yahoo, Nasdaq or Google Finance. Version 0.1.9 supports Android 8.0 and later and targets Android 15. The package name is `info.zhuoyin.marketviewer`.

See the [v0.1.9 release notes](docs/screenshots/v0.1.9/MANIFEST.md) for the changes and emulator results.

## Build on Linux

Run these commands from the repository root. Docker supplies JDK 17, the Android SDK, Gradle, and the emulator. The first build needs internet access for dependencies.

```sh
./build_android.sh verify
./build_android.sh assemble-debug
./build_android.sh instrumented-test
```

| Command | Result |
| --- | --- |
| `verify` | Compiles the app and instrumentation APKs, runs JVM unit tests, and runs Android lint. |
| `assemble-debug` | Writes `dist/android/debug/market-viewer-0.1.9-debug.apk`. |
| `screenshots` | Captures widgets, both language headers, landscape forms with the keyboard open, the historical chart, and portfolio screens. See the [capture manifest](docs/screenshots/v0.1.9/MANIFEST.md). |
| `session-screenshots` | During a live US overnight session, captures NVDA and AAPL detail, the watchlist, all three pinned widget sizes and two clock-injected examples. Set `MARKET_SHOT_DIR` to choose the output directory. |
| `instrumented-test` | Boots a disposable headless Android 15 emulator, runs the device tests, and stops the container. This command needs x86-64 Linux and an accessible `/dev/kvm`. |

The script uses the known local Momento toolchain images when present. On a fresh host it builds the matching SDK 36 or API 35 emulator image from this repository. Each build runs the Market Viewer entrypoint. Gradle checks the source and dependency inputs on every invocation. The build lock serializes commands that share the output directory.

Gradle keeps dependencies under `build/android/cache/`. Tests and lint write reports under `build/android/app/reports/`. The instrumentation run also exports stock-list and widget screenshots under `build/android/app/outputs/connected_android_test_additional_output/`. The debug signing identity stays in the user's Market Viewer state directory outside the repository.

## Use the app

Search for a ticker with the magnifier. Tap a search result or watchlist row to open Stock Detail. Select a range from 1D through 5Y to see candlesticks and trading volume. Tap the plus button in Search to add a ticker. Swipe left to remove a row. Open More → Edit Watchlist to drag a handle or use the red minus button. Each change also updates the pinned widgets. Tap **Undo** to restore a removed ticker. Tap a change capsule to switch between percentage and point changes.

Windows at least 600 dp wide and 480 dp tall show the watchlist beside the selected stock. The app remembers the last selected symbol. On the cover screen, Back returns from stock detail to the list.

Opening the app refreshes quotes in the background. Pull down on the list to refresh again. Swipe right on the 1D chart to compare the current price with an earlier trading day’s close. Hold the chart and drag to inspect a price. Expand News below My Position for ticker headlines. Open More → Business News for market headlines. Open More → P&L to see portfolio totals. Open More → Edit Positions to manage holdings, including tickers you removed from the watchlist. Open **More → Settings** to change the language, widget refresh interval, theme, or gain and loss colors. Open Stock Detail and scroll below Key Statistics to add a position. The app uses shares and average cost per share to calculate returns. The entry form uses the listing’s trade date for Today and its latest selectable date. For US stocks, trading after 9 PM Eastern belongs to the next trade date.

The app saves the language choice in DataStore. Compose and the widget service use `createConfigurationContext` with the selected locale. English uses `en-US`, and Simplified Chinese uses `zh-CN`. Follow System selects Chinese for any Chinese device locale and English for all others. Changing Language updates the open screen and every pinned widget.

## Widgets and preview

Add **Stocks 2×2**, **Stocks 2×4**, or **Stocks 4×4** from the launcher's widget picker. The medium widget spans four columns and two rows. The 2×2 and 2×4 widgets show the current extended-session price beside the ticker when a trade is available. During regular hours, that column disappears. The large widget keeps the company name below its ticker. Scroll inside a widget to see more tickers. Each extended price has a moon, sunrise or twilight half-disc to its left. The 2×2 shows up to five whole rows. Taller cells spread the extra space across those rows. Tap a ticker to open the app and refresh quotes. The 4×4 widget also supports manual refresh from its header button and visible footer. See the [widget captures and row counts](docs/screenshots/v0.1.9-widgets3/MANIFEST.md).

To open the preview on a device with the debug APK installed and ADB connected, run this command.

```sh
adb shell am start -n info.zhuoyin.marketviewer/.WidgetPreviewActivity
```

Choose the widget size, Fold cover or inner screen, and light or dark appearance. The preview uses labeled sample prices for repeatable screenshots. **Pin** asks the launcher to add the real widget with your saved watchlist. For a repeatable launch, use `--ei size 0|1|2`, `--ei screen 0|1` and `--ez dark true|false`. Supply one value for each extra. For example, this command opens the large light widget on the inner screen.

```sh
adb shell am start -n info.zhuoyin.marketviewer/.WidgetPreviewActivity --ei size 2 --ei screen 1 --ez dark false
```

## Project layout

| Location | Contents |
| --- | --- |
| `src/android/` | Gradle wrapper, version file, Compose screens, Yahoo client, DataStore, refresh scheduling, and widget providers. |
| `src/android/app/src/debug/` | Widget preview activity and its manifest. |
| `tests/android/` | JVM tests, Yahoo JSON fixtures, and emulator tests. |
| `docker/` | Toolchain definition and container build entrypoint. |
| `docs/design/` | Design specifications, tokens, mockups, and visual references. |

See [Market schedules](docs/market-schedule.md) for trade dates, holiday rules and listing calendars. Read the endpoint and failure behavior in [Data sources](docs/data-sources.md). Read the widget layout and scheduling decisions in [Refresh and widgets](docs/refresh.md).
