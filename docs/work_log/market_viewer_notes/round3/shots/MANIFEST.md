# Round 3 emulator captures

Market Viewer 0.1.2 ran on a Docker-hosted Pixel 6 API 35 emulator with KVM and America/New_York.
The timestamps below record screenshot completion on Sunday, December 6, 2026, in EST (UTC−05:00).
Each original PNG is a full 1080 × 2400 device screenshot. The widget ran in Pixel Launcher.

| Screenshot | Captured ET | Data and chart |
| --- | --- | --- |
| [list-overnight-dark.png](list-overnight-dark.png) | 22:01:44 | Live Yahoo regular prices and sparklines. Indigo moons identify current overnight quotes. |
| [detail-1d-overnight-dark.png](detail-1d-overnight-dark.png) | 22:01:46 | NVDA. Yahoo regular close and Blue Ocean overnight quote. Nasdaq last sale line with 3 points. First print Sun 9:00 PM EST at 136.05. |
| [detail-1d-overnight-light.png](detail-1d-overnight-light.png) | 22:01:47 | NVDA. Yahoo regular close and Blue Ocean overnight quote. Nasdaq last sale line with 3 points. First print Sun 9:00 PM EST at 136.05. |
| [detail-1d-overnight-voo-dark.png](detail-1d-overnight-voo-dark.png) | 22:01:51 | VOO. Yahoo regular close and Blue Ocean overnight quote. Nasdaq last sale line with 62 points. First print Sun 9:00 PM EST at 669.08. |
| [detail-1d-overnight-voo-light.png](detail-1d-overnight-voo-light.png) | 22:01:52 | VOO. Yahoo regular close and Blue Ocean overnight quote. Nasdaq last sale line with 62 points. First print Sun 9:00 PM EST at 669.08. |
| [detail-1d-overnight-aapl-dark.png](detail-1d-overnight-aapl-dark.png) | 22:01:56 | AAPL. Yahoo regular close and Blue Ocean overnight quote. Nasdaq last sale line with 3 points. First print Sun 9:00 PM EST at 344.93. |
| [detail-1d-overnight-aapl-light.png](detail-1d-overnight-aapl-light.png) | 22:01:57 | AAPL. Yahoo regular close and Blue Ocean overnight quote. Nasdaq last sale line with 3 points. First print Sun 9:00 PM EST at 344.93. |
| [widget-4x4-overnight-dark.png](widget-4x4-overnight-dark.png) | 22:02:07 | Live Yahoo regular prices and sparklines. Indigo moons identify current overnight quotes. |
| [detail-paused-dark.png](detail-paused-dark.png) | 22:02:10 | Injected clock, Mon Dec 7 at 8:30 PM ET. Replayed regular and extended session bars. Right-edge pause hatch. |
| [detail-holiday-light.png](detail-holiday-light.png) | 22:02:13 | Injected clock, Mon Jan 18, 2027 at 2 PM ET. Replayed prior session. Holiday resume at 9 PM. |

## Market data

The emulator received the Yahoo v7 batch at 22:01:41 EST. The opted-in batch returned BOATS Real Time Price for all 11 tickers.
For all three live detail charts, Sunday’s 9 PM point appears at the left edge of Monday’s trade date.
Yahoo v8 supplied zero candles for that window. The O/H/L/C fields therefore show dashes.
Nasdaq supplied individual last sales. The thin line joins nearby observations and stops at the last returned minute.
The quote time, the final chart minute and the screenshot time can differ.

| Symbol | Regular close | Overnight quote | Quote trade time ET | Chart source |
| --- | --- | --- | --- | --- |
| NVDA | 138.81 | 137.68 | 22:01:36 | Nasdaq last sale |
| VOO | 669.37 | 668.95 | 22:00:52 | Nasdaq last sale |
| AAPL | 345.87 | 345.55 | 21:57:46 | Nasdaq last sale |

The two injected-clock screenshots use a recorded December 4 NVDA chart. The instrumentation shifts its timestamps to the displayed trading day.
Their prices are replay data. The device status bar retains the actual capture time. The live screenshots use the production data clients.

## Comparisons

Each comparison places the agy reference on the left and the implementation on the right at equal widths. Both images keep their aspect ratios.
The widget comparison crops the launcher around the pinned widget. The original screenshot includes the full launcher.

- [detail-overnight-dark.png](../compare/detail-overnight-dark.png)
- [detail-overnight-light.png](../compare/detail-overnight-light.png)
- [list-overnight-dark.png](../compare/list-overnight-dark.png)
- [widget-4x4-overnight-dark.png](../compare/widget-4x4-overnight-dark.png)

[Per-ticker schedules](../resolved-schedules.md) · [Capture timestamps](capture-times.tsv) · [Chart observations](capture-charts.tsv) · [Provider quote records](round3-quotes.json)
