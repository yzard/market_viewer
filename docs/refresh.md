# Refresh and widgets

To diagnose a missed refresh, record the symbol, session, last successful fetch and next due time. Check the foreground and widget schedules separately. Compare a second run with the same clock and quote fixture.

The app displays saved quotes while refreshing. It deduplicates symbols and requests up to 50 per Yahoo batch. Each batch can take up to six seconds. The app publishes successful rows as they arrive, then allows three seconds total for alternative sources. The foreground and widgets reuse quotes fetched within five seconds in the same market session. A missing batch row also gets a five-second pause before another batch attempt.

Launch leaves watchlist charts to the foreground loader. Manual and widget refreshes save batch prices before fetching missing or stale charts, with a six-second budget for that chart pass. Failed requests preserve the last saved prices and their timestamps.

The watchlist and widget sparklines share a fixed horizontal axis from the scheduled regular open to the scheduled close. Timestamped samples keep their time positions, including gaps. For older snapshots without sample timestamps, prices are spaced within the observed part of the session. The untraded portion remains empty. Before the regular open, a completed prior session can still use the full width.

For US stocks, the app and widgets check the saved sparkline after the scheduled regular close. A normal day has 78 five-minute intervals and a 1 PM close has 42. A closing print may add one more point. A shorter series or fewer than half the expected observations triggers a chart request even when the price is fresh. The app keeps gaps in the source series and reuses complete charts. During regular trading, repeated prices in the same five-minute bucket update the last point.

The widget interval defaults to 15 minutes. The visible app polls even when widgets use Manual only. Each foreground batch requests only symbols due for an update. It includes the visible detail symbol first.

| Market session | Quote interval | Visible 1D chart reconciliation |
| --- | --- | --- |
| Regular | 10 seconds | 60 seconds |
| Pre-market and after hours | 15 seconds | 120 seconds |
| Overnight | 30 seconds | 60 seconds for the Nasdaq last-sale trace |
| Crypto | 15 seconds | 60 seconds |
| Paused, weekend or holiday | One settlement after close, then wait for the next open | Idle |

| Widget interval | Background work |
| --- | --- |
| 1 or 5 minutes | An exact alarm starts expedited work when access allows it. Otherwise an inexact alarm and delayed work share one fetch. Overnight uses five minutes. |
| 15 or 30 minutes, or 1 hour | A periodic WorkManager request requires a connected network. |
| Manual only | The 4×4 refresh control starts a worker. Tapping a ticker opens the app for a foreground refresh on any size. |

Widget providers schedule work only while at least one instance exists. Changing the interval replaces or cancels the old schedule. A queued worker reads the current setting before fetching. On boot or app replacement, a receiver restores the schedule. The legacy widget update period is zero.

One- and five-minute timers use the earliest deadline across the watchlist. Overnight, pre-market, regular trading and after hours count as active. Overnight widgets use five minutes. At pre-market open they resume the selected interval. A close schedules a final refresh two minutes later, then the next session open. A crypto ticker can keep a mixed watchlist active during a US holiday.

Android can batch network work and delay alarms in Doze, the low-power state for idle devices. Samsung battery controls can delay work further. A one-minute selection is a requested cadence. It cannot guarantee a one-minute delivery time. Short intervals can use more battery and encounter Yahoo rate limits more often. On Android 12 and later, the one-minute setting offers a link to Alarms & reminders when the app lacks access. While the screen is off, the one-minute setting uses a five-minute minimum between attempts. Waking the screen restores the selected interval. [Android alarm scheduling](https://developer.android.com/develop/background-work/services/alarms)

## Periodic widget timing in 0.1.4

At the 15-minute setting, all pinned widgets share one WorkManager 2.10.0 request. Its period is 900,000 ms (`900_000`). Omitting the flex interval gives it the full 900,000 ms period. The request uses `NetworkType.CONNECTED` and `ExistingPeriodicWorkPolicy.UPDATE`.

A first pin renders the cache immediately. New work is eligible immediately. Updating existing work keeps its schedule. After a successful periodic run, the next run becomes eligible about 15 minutes after worker completion. Under prompt dispatch, add the time to fetch quotes and redraw the widget. The displayed Eastern timestamp comes from the newest cached quote fetch.

Android sets no hard maximum for a visible update, even on an awake phone. Doze can defer work across multiple intervals. Network delays, failed fetches, and launcher redraws can also delay a new timestamp.

In 0.1.3, a manual refresh at 10:52 PM could cause a periodic worker at 11:06:59 PM to skip its fetch. The next run could then start around 11:22 PM, almost 30 minutes after the manual refresh. Version 0.1.4 fetches on each valid periodic invocation, even shortly after a manual refresh. Foreground timers and short widget alarms still check their own deadlines. [Investigation of version 0.1.3](round3c-refresh-findings.md)

## Widget layout

Each provider uses a native `ListView` backed by a `RemoteViewsService`. The service supplies each row with the current ticker, price, change, and a small chart bitmap. This supports launcher scrolling on API 26 and gives each width tier control over the bitmap and columns. Compose and widgets use the same sparkline drawer and color mapping. Android deprecated the service-based adapter API in API 35. It remains available for this collection design. [Android collection widgets](https://developer.android.com/develop/ui/views/appwidgets/collections) · [RemoteViews API](https://developer.android.com/reference/android/widget/RemoteViews)

The app normalizes the two valid widths and heights from the launcher. Portrait uses the narrower width and taller height. Landscape uses the wider width and shorter height. Missing values use the other valid dimension or the provider default. With no exact sizes, Android selects a layout by orientation.

On API 31 and later, exact reported sizes take priority. A distinct orientation pair can supplement them when its height reaches the shortest reported height. AOSP selects the fitting key with the smallest squared distance in width and height. With no fit, AOSP chooses the smallest area. A guessed tall, narrow key can win in a wide cell. The app therefore omits guessed tall sizes. [AOSP RemoteViews selection](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android15-release/core/java/android/widget/RemoteViews.java#5995)

The 2×2 lists up to five whole tickers. Its scrollable list keeps the full watchlist. A centered sizing view bounds the list to the selected layout on every supported API. Extra host height adds equal space at both ends if the launcher underreports its height. A shorter host can trim the last row. Exact five-row fill requires accurate bounds from the launcher.

When row height exceeds 35 dp, the widget can use larger text. Android measures the prices and symbols before it selects a font size. Font growth stops at a row height of 56 dp. The adapter identity includes the widget ID, dimensions, density, theme, color setting, and language. Debug builds log launcher sizes, orientation, provider and adapter dimensions under `MVWidgetSize`.

At the 162 dp reference height, the 2×2 and 2×4 widgets fit five whole tickers between their corner insets. Both show a sparkline even on the narrow cover. All sizes reserve the same space before the sparkline on rows with and without an extended quote. During regular hours, the symbol gets that space back. The 4×4 widget also shows the company name on the second line.

With a populated watchlist, the 2×2 and 2×4 widgets have no manual refresh control. Tap a ticker to open the app and refresh. The 4×4 header refresh button and visible caption also refresh quotes directly. The selected interval and best-effort screen-on refresh still apply to all sizes. An empty watchlist retains its refresh placeholder.

Each widget accepts horizontal and vertical resizing. The provider XML sets target cells and minimum and maximum resize bounds from the design. The debug preview and emulator tests cover three widget sizes on both Fold screen budgets in both themes. A framework-host test exercises real service binding and watchlist updates. Physical Samsung launcher placement and overnight refresh cadence need device testing.

## Incremental updates

In v0.1.6, foreground ticks fetch only the live quote batch (`v7/finance/quote`) and merge the new price, change, and last-sale fields into the loaded snapshot. A routine tick does not refetch full chart history, Key Statistics, 52-week bounds, or other static fields. Full history reconciliation stays on the slower 60–120 second cadence in [Refresh v0.1.6](design/refresh-v016.md).

UI updates stay scoped to the affected elements. A routine tick updates only changed row values (price, change, sparkline tail), Detail header quote, latest `1D` candle or point, and position P&L. The app never rebuilds the watchlist, remounts Stock Detail, or redraws the whole chart on an in-scale tick.

If every displayed quote field and timestamp matches the cached snapshot, the ticker is a no-op and emits no UI state.

The app never skips a redraw when a sharp spike or drop would clip or mislead. A new high or low triggers a rescale when it falls outside the Y-axis labels or breaches the padded visible range by at least 1%. A session or X-axis boundary crossing also triggers a rescale and visible-path redraw without refetching full history.

| Tick result | Condition | Action |
| --- | --- | --- |
| Unchanged | Displayed quote fields and timestamps match cache | No-op (no state emit) |
| Small in-scale move | Price stays inside the safe padded Y-axis range and current X-axis domain | Merge quote and update only the last point or candle |
| Out-of-scale move | New high or low is outside axis labels or breaches the padded range by at least 1% | Rescale axes and redraw the visible path |

### Fetch vs reuse

| Data | Foreground tick (10–30 s) | Slower refresh or trigger |
| --- | --- | --- |
| Live quote batch (price, change, extended print, active day high/low/volume) | Fetch and merge into cached snapshot | Same batch with backoff on errors or HTTP 429 |
| Active Detail `1D` chart | Reuse history and merge last candle or point (rescale if out-of-scale) | Full chart refetch every 60 s (regular/crypto/overnight trace) or 120 s (pre/post) |
| Multi-day charts (`1W`–`5Y`) | Reuse cached series | Initial load, range switch, trade-date change, or manual refresh |
| Watchlist sparklines | Reuse series and append live price in regular/crypto | Full sync every 5 minutes in regular/crypto, reused in extended/overnight |
| Static metadata and Key Statistics (52W high/low, prev close, exchange, schedule) | Reuse from loaded snapshot | Initial load, trade-date change, or manual refresh |
| Position P&L and splits | Recompute P&L locally from merged quote | Split check at most once per trade date |
| Business News | No requests | Open More → Business News, or expand News below My Position for ticker headlines. Cached headlines last five minutes. |

Foreground polling runs inside the activity’s STARTED lifecycle. Full overlays that leave the market screen (Settings, Edit Positions, and Search without an opened detail view) pause it, while the P&L page keeps it running, while **Edit Watchlist keeps foreground polling active** so in-place edits and the visible Two-Pane Detail pane stay live without falsely showing `"Delayed · Retrying"`. The visible ticker leads the batch. Failed batches retry after 30, 60, 120 and then 300 seconds, with 15 percent jitter and a 300-second cap. The Yahoo session also honors its own cooldown. Widget interval changes only reconfigure widget work. The app saves changed live quotes for widgets at most once a minute and when the activity stops.

### Idle redraw and animation invariant (v0.1.8)

Steady-state screens (`StockList`, `StockDetail`, `EditWatchlist` at rest) must not run infinite animations or redraw continuously when quotes are unchanged (`0 fps` idle target, allowing battery conservation and deterministic accessibility/UI-automation settling). The `LiveStatus` indicator uses a **static `5dp` green dot** at rest (no `rememberInfiniteTransition`; an optional bounded `360ms` one-shot pulse is permitted only when displayed quote values actually change, never on no-op polls). Transient loading shimmers (`ChartSkeleton`, `LoadingBar`) run strictly while their loading state is active and unmount immediately on completion or error. The display clock ticks once per minute, never per second. See [round7-v018.md](design/round7-v018.md) §1.

## Launch refresh and the stale banner (v0.1.9)

Each time the activity starts, the app runs one full quote refresh right away. That covers a cold launch, a return from the background, and recreation after fold or unfold. Starts within 10 seconds of the last full refresh are skipped. The poller also resets, so its first tick runs immediately. Rows keep their cached values while the refresh runs. The overflow menu no longer has a Refresh Now item. Pull-to-refresh, the banner's Retry button, and the widget refresh icon remain.

Quote data is fresh when the newest successful quote is less than two hours old (`STALE_AFTER_MS = 7_200_000`). A quote counts as successful when it was written from a network response, either a full refresh or a live poll; its `fetched` time is when the response arrived. The yellow banner (`Quotes may be out of date · Updated 3h ago`) appears only when the data isn't fresh **and** at least one attempt in this foreground session has finished. A failure on some rows alone never shows the banner. The red banner remains for an empty cache after a failed attempt. Short delays under two hours appear only as the `Delayed · Retrying` live status. [Round 8 §4](design/round8-v019.md)

Removing a watchlist ticker keeps its position. Cached quotes are kept for the watchlist and for every held symbol, so a re-add or the P&L page shows values at once.

## Screen-on widget refresh (v0.1.9)

Android only delivers `ACTION_SCREEN_ON` to receivers registered at runtime. A manifest declaration is ignored. The app registers one receiver for `ACTION_SCREEN_ON` and `ACTION_USER_PRESENT` in `MarketApplication.onCreate()`, with `RECEIVER_NOT_EXPORTED`. On each broadcast:

1. If no widget is pinned, it stops.
2. Widgets redraw from the cache right away. Captions, trade dates, and closed or paused labels change with the clock, so this keeps them correct without a network request.
3. A quote fetch is skipped if one started less than 60 seconds ago, or if the newest widget quote is less than 60 seconds old. It is also skipped when every market is closed and the cache already includes the post-close settlement.
4. Otherwise the receiver enqueues a unique expedited one-time `QuoteWorker` (`widget-screen-on`, `KEEP`, `NetworkType.CONNECTED`, `RUN_AS_NON_EXPEDITED_WORK_REQUEST` when quota runs out). Its trigger is `ScreenOn`, which ignores the interval deadline, like the widget refresh action.

Delivery is best effort.

- While the process is cached, Android 14 and later queue context-registered broadcasts and may merge them. The Broadcasts overview names `ACTION_SCREEN_ON` as an example of a deferred broadcast. Queued broadcasts arrive when the process leaves the cached state. [Android 14 behavior changes](https://developer.android.com/about/versions/14/behavior-changes-all) · [Broadcasts overview](https://developer.android.com/guide/components/broadcasts)
- If the process has been killed, no receiver exists. This includes Samsung sleeping and deep-sleeping apps. Nothing happens until the next scheduled run starts the process and registers the receiver again.
- The app does not use a foreground service to stay alive. The battery cost and persistent notification are not justified for this feature.

Periodic work and the short-interval schedulers provide the fallback for timed intervals. Android controls when they run. Manual mode has no scheduled fallback.

Doze can delay a refresh until the device wakes and the network returns. The connected-network constraint keeps work queued while the device is offline. Screen-on requests share a 60-second debounce window. A fetch can include extra chart or fallback requests when a quote is missing. Android can downgrade expedited work when the app uses its quota. Devices below API 31 use a silent notification for expedited work.
