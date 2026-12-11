# Round 3b capture record

Market Viewer 0.1.3 ran on a Docker-hosted Pixel 6 emulator with Android API 35. The display used America/New_York. Each original PNG measures 1080 × 2400 pixels.

## Live overnight detail

These captures use app code from `03d5b19` and the capture runner from `59d1212`. The app refreshed its watchlist from live providers on Sunday, December 6, 2026. The capture used the system clock. All times in the tables are Eastern Standard Time.

| Image | Capture time | Nasdaq points | Last chart point | Header trade time | Lag | Amber caption |
| --- | --- | ---: | --- | --- | --- | --- |
| [detail-1d-overnight-nvda-light.png](detail-1d-overnight-nvda-light.png) · [Compare](../compare/detail-1d-overnight-nvda-light.png) | 10:39:54 PM | 62 | 10:01 PM | 10:39:38 PM | 38m 38s | Yes |
| [detail-1d-overnight-nvda-dark.png](detail-1d-overnight-nvda-dark.png) · [Compare](../compare/detail-1d-overnight-nvda-dark.png) | 10:39:54 PM | 62 | 10:01 PM | 10:39:38 PM | 38m 38s | Yes |
| [detail-1d-overnight-aapl-light.png](detail-1d-overnight-aapl-light.png) · [Compare](../compare/detail-1d-overnight-aapl-light.png) | 10:39:59 PM | 59 | 10:01 PM | 10:39:18 PM | 38m 18s | Yes |
| [detail-1d-overnight-aapl-dark.png](detail-1d-overnight-aapl-dark.png) · [Compare](../compare/detail-1d-overnight-aapl-dark.png) | 10:39:59 PM | 59 | 10:01 PM | 10:39:18 PM | 38m 18s | Yes |

The time after “through” comes from the last plotted sale. Both headers used Yahoo’s BOATS Real Time Price quote. The amber dot appears when the difference exceeds ten minutes. The chart contains only reported sales.

The live NVDA screen shows the Dec 4 regular session in both the idle readout and statistics. Open is 140.05, High is 141.18, Low is 136.51 and Close is 138.81. The previous close is 150.57.

## Watchlist, widgets and injected clocks

| Image | Capture time | Data and clock |
| --- | --- | --- |
| [list-overnight-dark.png](list-overnight-dark.png) · [Compare](../compare/list-overnight-dark.png) | 10:39:46 PM | Live watchlist and system clock. |
| [widget-2x2-overnight-dark.png](widget-2x2-overnight-dark.png) · [Compare](../compare/widget-2x2-overnight-dark.png) | 10:40:10 PM | Pinned on Pixel Launcher. Live watchlist and system clock. |
| [widget-2x4-overnight-dark.png](widget-2x4-overnight-dark.png) · [Compare](../compare/widget-2x4-overnight-dark.png) | 10:40:17 PM | Pinned on Pixel Launcher. Live watchlist and system clock. |
| [widget-4x4-overnight-dark.png](widget-4x4-overnight-dark.png) · [Compare](../compare/widget-4x4-overnight-dark.png) | 10:40:23 PM | Pinned on Pixel Launcher. Live watchlist and system clock. |
| [detail-paused-dark.png](detail-paused-dark.png) · [Compare](../compare/detail-paused-dark.png) | 10:40:27 PM | App clock set to Mon Dec 7, 2026, 8:30 PM ET. Dec 4 NVDA fixture mapped to Dec 7. |
| [detail-holiday-light.png](detail-holiday-light.png) · [Compare](../compare/detail-holiday-light.png) | 10:40:30 PM | App clock set to Mon Jan 18, 2027, 2:00 PM ET. Dec 4 NVDA fixture mapped to Fri Jan 15. |

The paused and holiday captures use recorded prices. Android’s status bar keeps the capture clock. The detail header uses the injected clock.

Each comparison shows the agy mockup on the left and the implementation on the right. Widget comparisons crop the launcher around each pinned widget. The original files retain the full launcher screen.

The two NVDA mockups also provide the design reference for AAPL. The live instruments, prints and prices can differ from the mockup examples. The idle readout follows the requested regular-session rule. Selection shows the selected candle or sale.

The large widget shows the Dec 7 trade date. The list keeps the Dec 6 calendar date above its Dec 7 session strip. All three widget sizes keep regular-session percent change in the capsule.

The TSV files record the capture times and chart observations. The JSON snapshot contains the public market values used by the watchlist and widgets. [Capture times](capture-times.tsv) · [Chart observations](capture-charts.tsv) · [Watchlist snapshot](round3-quotes.json)
