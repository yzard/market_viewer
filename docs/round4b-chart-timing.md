# Round 4b chart timing and layout

The first chart appeared within 500 ms of Yahoo history in all eight final runs. Each run opened NVDA in a fresh instrumentation process.

## History ready to first chart pixels

| Nasdaq condition | Before, Pixel 6 (ms) | After, Pixel 6 (ms) | After, unfolded foldable (ms) |
| --- | ---: | ---: | ---: |
| Immediate replay | 145–289 | 70–215 | 69–220 |
| 2,000 ms added per Nasdaq response | 4,017–4,315 | 56–200 | 65–227 |
| Both Nasdaq connections blocked | 20,103–20,246 | 59–203 | 62–209 |
| Live NVDA overnight | 4,724–5,918 | 73–236 | 31–176 |

The immediate baseline is a cold open. The delayed and live baseline ranges span the opens in the original report. The blocked baseline uses the controlled Yahoo replay. [Before-fix investigation](round4b-chart-rootcause.md)

Both Android 15 emulators ran in Docker with KVM, SwiftShader, disabled animations and Manual refresh. The timing probe required a 2200 × 1768 landscape activity at 320 dpi. The Pixel 6 matched the baseline profile. The foldable also had a populated watchlist.

The replay passed 245 five-minute records through the production Yahoo parser. It returned 82 candles. Both successful Nasdaq responses supplied 245 overnight prints. The slow replay delayed each response independently. The blocked replay routed only Nasdaq chart connections through a loopback proxy that accepted TCP and never answered HTTP CONNECT.

The live runs used Yahoo and Nasdaq on December 7, 2026. Yahoo returned 65 candles from an earlier session. The active overnight window had zero eligible candles. The first screenshot showed the session bands, axes and pending caption. Nasdaq supplied the line afterward.

## Reading the measurement

The probe timestamps the parsed history return on the UI thread with Android elapsed realtime. A separate thread takes display screenshots at a target interval of 125 ms. The detector requires more than 400 pixels of each of the three session fills in the right pane of a 550 × 442 thumbnail.

The interval starts at the last negative capture start and ends at the first positive capture end, relative to history ready. It bounds the visible frame. The three absolute timestamps below are milliseconds since boot. The last two columns show elapsed time since history ready.

| Profile | Condition | History ready | Last negative start | First positive end | Default update after ready (ms, points) | Final update after ready (ms, points) |
| --- | --- | ---: | ---: | ---: | --- | --- |
| Pixel 6 | Immediate replay | 104695 | 104765 | 104910 | 148 ms, 245 points | 148 ms, 245 points |
| Pixel 6 | 2,000 ms added per Nasdaq response | 107783 | 107839 | 107983 | 2,130 ms, 245 points | 4,139 ms, 245 points |
| Pixel 6 | Both Nasdaq connections blocked | 114615 | 114674 | 114818 | No usable response | 20,092 ms, 0 points |
| Pixel 6 | Live NVDA overnight | 137462 | 137535 | 137698 | 1,303 ms, 276 points | 3,546 ms, 277 points |
| Foldable | Immediate replay | 833297 | 833366 | 833517 | 139 ms, 245 points | 139 ms, 245 points |
| Foldable | 2,000 ms added per Nasdaq response | 836494 | 836559 | 836721 | 2,064 ms, 245 points | 4,076 ms, 245 points |
| Foldable | Both Nasdaq connections blocked | 843645 | 843707 | 843854 | No usable response | 20,068 ms, 0 points |
| Foldable | Live NVDA overnight | 866769 | 866800 | 866945 | 3,703 ms, 276 points | 4,744 ms, 277 points |

An exploratory fold run during device testing gave upper bounds of 1,109 ms with delayed responses and 1,252 ms with blocked connections. Its screenshot loop resized every capture and did not check the source orientation. Subsequent inspection found the emulator back in portrait between instrumentation runs. The final probe checks the activity size. Its fixed landscape framebuffer also avoids rotation between launches. A short display interval under every startup condition remains unverified.

To repeat the measurement on an API 35 test emulator, install the app and its instrumentation APK. Set Manual screen rotation, a 2200 × 1768 landscape window, 320 dpi and disabled Android animations. Run the following command once for each of `immediate`, `slow`, `blocked` and `live`. For live measurements, enable network access.

```sh
adb shell am instrument -w -e class info.zhuoyin.marketviewer.ChartFrameProbe \
  -e latency slow info.zhuoyin.marketviewer.test/info.zhuoyin.marketviewer.MarketTestRunner
adb logcat -d -s ChartFrame:I '*:S'
```

The test stores timestamped thumbnails under the app’s `files/frames-<mode>` directory. The production APK contains no probe. Yahoo parses and rolls history on an I/O worker. Nasdaq parses both responses on an I/O worker. The chart caches the filtered series and price bounds. Drawing scans adjacent overnight points once without allocating pairs.

## Chart height and statistics

| Window in pixels | DPI | Usable pane (dp) | Chart (dp) | Header y (dp) | First row bottom / viewport bottom (dp) | Complete rows |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 2200 × 1768, unfolded landscape | 320 | 828 | 248 | 547–567 | 597.5 / 852 | 5 of 5 |
| 2448 × 1848, two panes | 420 | 648 | 194 | 493–513 | 543.6 / 672 | 5 of 5 |
| 2448 × 1848, two panes | 440 | 616 | 185 | 485–505 | 535.6 / 640 | 4 of 5 |
| 2448 × 1848, two panes | 460 | 586.8 | 176 | 496–516 | 546.4 / 610.8 | 3 of 5 |
| 2160 × 1080, single pane | 440 | 344.7 | 160 | 76–96 | 126.9 / 368.7 | 8 of 8 |
| 1800 × 750, short single pane | 400 | 252 | 160 | 76–96 | 126.8 / 276 | 5 of 8 |
| 1080 × 2343, portrait with Yahoo held | 440 | 804 | 241 | 631–651 | 681.5 / 828 | 5 of 5 |
| 2200 × 1768, Pixel 6 timing profile | 320 | 805 | 242 | 564–584 | 614.5 / 852 | 5 of 5 |

The bounds use dp from the top of the activity. The viewport ends above the bottom system inset. Measurements used the extended-hours header at default font scale and no detail scrolling. The normal statistics table retains the Close metric and uses five paired rows. The compact layout shows the closing price in the header and eight individual rows beside the chart.

The JVM cases use the design’s reference inset budgets. The renderer reserves 20 dp for the time axis. With no volume it assigns the entire volume allocation to candles.

| Reference window (dp) | Usable height (dp) | Chart (dp) | Candles with volume (dp) | Volume (dp) |
| --- | ---: | ---: | ---: | ---: |
| 393 × 852 | 792 | 238 | 182 | 36 |
| 852 × 393 | 349 | 160 | 112 | 28 |
| 840 × 1100 | 1048 | 296 | 232 | 44 |
| 1100 × 840 | 788 | 236 | 181 | 35 |
| 933 × 704 | 648 | 194 | 145 | 29 |
| 852 × 643 | 587 | 176 | 128 | 28 |
| 345 × 844 | 784 | 235 | 180 | 35 |

The capture manifest contains the four full-display PNGs and build results. [Release manifest](screenshots/v0.1.5/MANIFEST.md)
