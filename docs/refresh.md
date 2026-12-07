# Refresh and widgets

The default interval is 15 minutes. The default theme follows the system. DataStore supplies one settings record to the app and all widget sizes.

| Interval | Visible app | Widgets |
| --- | --- | --- |
| 1 or 5 minutes | A lifecycle coroutine refreshes when quotes are due. | An inexact `AlarmManager.setAndAllowWhileIdle` alarm enqueues a network-constrained worker and schedules the next alarm. |
| 15 or 30 minutes, or 1 hour | The same coroutine uses the selected interval. | A unique periodic WorkManager request requires a connected network. |
| Manual only | Pull down, choose **Refresh Now**, or tap **Retry**. | Tap the header refresh icon or the scrollable footer. |

The app runs its timer while the activity is visible. Returning to a fresh list preserves its scroll position and its next refresh time. Adding a ticker requests that ticker's chart. Manual refresh updates charts, quotes and news in every session. A scheduled overnight refresh reuses regular sparklines when the regular close time matches. A shared lock prevents overlapping writes from the activity and workers.

Widget providers schedule work only while at least one instance exists. Changing the interval replaces or cancels the old schedule. A queued worker reads the current setting before fetching. On boot or app replacement, a receiver restores the schedule. The legacy widget update period is zero.

One- and five-minute timers use the earliest deadline across the watchlist. Overnight, pre-market, regular trading and after hours count as active. Overnight widgets use five minutes. At pre-market open they resume the selected interval. A close schedules a final refresh two minutes later, then the next session open. A crypto ticker can keep a mixed watchlist active during a US holiday.

Android can batch network work and delay alarms in Doze, the low-power state for idle devices. Samsung battery controls can delay work further. A one-minute selection is a requested cadence. It cannot guarantee a one-minute delivery time. Short intervals can use more battery and encounter Yahoo rate limits more often. The app uses inexact alarms without an exact-alarm permission. [Android alarm scheduling](https://developer.android.com/develop/background-work/services/alarms)

## Periodic widget timing in 0.1.4

At the 15-minute setting, all pinned widgets share one WorkManager 2.10.0 request. Its period is 900,000 ms (`900_000`). Omitting the flex interval gives it the full 900,000 ms period. The request uses `NetworkType.CONNECTED` and `ExistingPeriodicWorkPolicy.UPDATE`.

A first pin renders the cache immediately. New work is eligible immediately. Updating existing work keeps its schedule. After a successful periodic run, the next run becomes eligible about 15 minutes after worker completion. Under prompt dispatch, add the time to fetch quotes and redraw the widget. The displayed Eastern timestamp comes from the newest cached quote fetch.

Android sets no hard maximum for a visible update, even on an awake phone. Doze can defer work across multiple intervals. Network delays, failed fetches, and launcher redraws can also delay a new timestamp.

In 0.1.3, a manual refresh at 10:52 PM could cause a periodic worker at 11:06:59 PM to skip its fetch. The next run could then start around 11:22 PM, almost 30 minutes after the manual refresh. Version 0.1.4 fetches on each valid periodic invocation, even shortly after a manual refresh. Foreground timers and short widget alarms still check their own deadlines. [Investigation of version 0.1.3](round3c-refresh-findings.md)

## Widget layout

Each provider uses a native `ListView` backed by a `RemoteViewsService`. The service supplies each row with the current ticker, price, change, and a small chart bitmap. This supports launcher scrolling on API 26 and gives each width tier control over the bitmap and columns. Compose and widgets use the same sparkline drawer and color mapping. Android deprecated the service-based adapter API in API 35. It remains available for this collection design. [Android collection widgets](https://developer.android.com/develop/ui/views/appwidgets/collections) · [RemoteViews API](https://developer.android.com/reference/android/widget/RemoteViews)

API 31 and later receive a size-to-layout map for the launcher's reported sizes. Older launchers use the minimum dimensions from the widget options. Resizing a widget rebuilds the layout. The adapter identity includes the widget ID, dimensions, theme, and color setting.

| Available width | Sparkline | Columns |
| --- | --- | --- |
| Under 155 dp | Hidden | Ticker and values |
| 155–239 dp | 34 × 20 dp | Compact chart between ticker and values |
| 240–289 dp | 52 × 24 dp | Medium chart and company name |
| At least 290 dp | 64 × 26 dp | Full chart and company name |

The 2×2 and 2×4 providers show three complete ticker rows on Pixel Launcher. The 4×4 shows six and includes a date and refresh header. A 4×4 below 310 dp shows five rows. A 2×2 stretched to 280 dp or taller shows six. The adapter still exposes the entire watchlist.

Android sizes its native scroll thumb from the visible fraction of the list. RemoteViews cannot set a fixed thumb length and position for each provider. A noninteractive image in the card’s FrameLayout supplies the design cue. The pill is 28 dp tall on small and medium cards and 48 dp on large cards. It appears when the list contains more tickers than the card can show. The native list handles the scroll gesture.

Each widget accepts horizontal and vertical resizing. The provider XML sets target cells and minimum and maximum resize bounds from the design. The debug preview and emulator tests cover three widget sizes on both Fold screen budgets in both themes. A framework-host test exercises real service binding and watchlist updates. Physical Samsung launcher placement and overnight refresh cadence need device testing.
