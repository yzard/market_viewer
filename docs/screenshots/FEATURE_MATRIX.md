# Market Viewer 0.1.1 feature matrix

The pass used a Docker-hosted Pixel 6 emulator, API 35, Pixel Launcher, KVM, and America/New_York. The connected test suite ran offline. A separate online instrumentation pass used live Yahoo data and pinned real widgets. TESTNA and TESTCLOSED exist only in the test application. The installed base APK and the exported debug APK had the same SHA-256 digest.

| Feature | Result | What the emulator demonstrated |
| --- | --- | --- |
| Fresh-install defaults | PASS | After clearing package data, the store reported Follow System, 15 minutes, and inversion off. The visible checkmarks matched both selected options. |
| Watchlist scrolling and refresh | PASS | A swipe reached TSLA and a reverse swipe returned to VOO. Pulling down completed a new fetch and advanced the saved refresh time. |
| Watchlist add and edit | PASS | A manual search add inserted TESTNA. Edit Watchlist removed it and Done exited edit mode. |
| Refresh intervals | PASS | Settings selected and saved 1, 5, 15, and 30 minutes, 1 hour, and Manual only. |
| Gain and loss colors | PASS | The switch changed the rendered VOO capsule. The chart test compared the same pixels before and after inversion for bullish and bearish candles. |
| Light, Dark, and Follow System | PASS | The app changed palette in Settings. The pinned widget followed explicit app themes and both system night modes. Each widget size rendered in both palettes. |
| Search results and suggestions | PASS | Live NVDA search returned NVIDIA Corporation. The empty search showed MSFT, SPY, AVGO, BRK-B, NFLX, BTC-USD, and the manual-entry hint. Suggestions remained below active results. |
| Open detail and return | PASS | A watchlist row, a Yahoo result, and a suggested stock opened Stock Detail. Back restored the NVDA query and result. The returned TESTNA row had the same screen coordinate. |
| Manual add and View | PASS | An empty search response offered Add "TESTNA" anyway. Its plus button displayed “Added TESTNA to your watchlist”. View closed Search and brought the row into view. |
| All six chart ranges | PASS | The test selected 1D, 1W, 1M, 3M, 1Y, and 5Y, then waited for the rendered chart to identify NVDA and the requested range. Dark and light captures cover 1D and 1Y. |
| Detail membership | PASS | Adding MSFT changed the pill to Remove. Removing MSFT showed the Undo action and cleared membership in the store. |
| Extended hours and market close | PASS | Live NVDA showed an after-hours price and shaded session. The offline TESTCLOSED fixture retained its price with an empty day chart. View 1W opened weekly candles. |
| Unavailable data | PASS | TESTNA retained its row, dashed line, price dash, and N/A badge. Detail showed the unavailable panel and retry. The widget test checked the dash, badge, and narrow background across four width tiers. |
| News | PASS | The expanded sheet displayed the headline list and sticky hint. A headline opened Chrome’s CustomTabActivity. The test also asserted all four color parameters in both themes. |
| Widget placement and row counts | PASS | Pixel Launcher accepted all three pin requests. UI Automator counted exactly 3, 3, and 6 visible ticker labels at the top in dark and light modes. |
| Widget scrolling and refresh | PASS | All three native lists scrolled to later tickers. Tapping each smaller widget’s footer and the large widget’s header advanced the stored refresh time. |

## Differences and failures found during the work

- The first compilation found an unsupported Compose inset constant. A separate test compilation found that the custom instrumentation runner needed an explicit test dependency. Both compilation errors were fixed.
- The first cleared-data assertion expected Android to expose the selected state on the label node. The store had the correct values. The revised assertion also reads the blue checkmark beside each label.
- The first Chrome launch stopped at the browser’s welcome screen. The capture now continues without an account and waits for the resumed custom-tab activity.
- One repeat of the online pass timed out waiting for the NVDA result. That run recorded no search request from the new test process. The capture now closes the previous browser task, focuses the input, and waits for the results section.
- An early detail capture showed the candle readout over the first axis label. Placing the readout above the Canvas gave both elements their own space.
- Refreshing from the 2×4 footer could expose the previous app activity after the worker started. The footer now uses a separate Android task. The capture checks that Pixel Launcher remains in front after every refresh.
- Pixel Launcher allocates taller cards than the mockups. Rows expand to fit those cards. The scroll cue uses the fixed FrameLayout pill because Android sizes its native thumb from the visible fraction of the list.
- The 4000 ms search snackbar uses Compose’s Short duration. The UI test exercises View while it is visible. It does not measure expiration with a stopwatch.

The chart readout shows the latest candle. The design marks drag-to-scrub and the compact scrolled title as optional. This version omits both.

The widget tests cover Pixel Launcher and simulated Fold size budgets. They do not establish physical Samsung launcher behavior or overnight scheduler timing. See the [capture manifest](MANIFEST.md) for individual images.
