# Market Viewer 0.1.9 round 8d and 8e evidence

The Pixel 6 API 35 emulator rendered these captures at 420 dpi and a 28 dp widget corner radius. Fold dimensions simulate launcher cells. The physical Z Fold 8 was unavailable.

The 48 before images use production source from `56b6088`. The 101 after images use `f6a711c`. Both runs use the same replayed watchlist, including four extra tickers to fill the tallest baseline. The widget captures inflate the app’s RemoteViews, bind the actual row renderer, and measure and draw the list at each size. Separate framework-host tests bind the real provider and service. All 149 PNGs are under 300,000 bytes. The largest is 257,168 bytes.

## Widget measurements

The font columns list the symbol, session price, regular price, and percentage in dp. The session price is hidden during regular trading. Rows divide the available height equally to within one pixel on tall 2×2 cells. Row body heights exclude the divider and rounding padding.

| 2×2 cell (dp) | Before | After | Body height (dp) | Overnight fonts | Regular fonts (symbol / price / %) |
| --- | ---: | ---: | ---: | --- | --- |
| 132x200 | 6 | 5 | 36 | 8.5 / 7.5 / 8.5 / 7 | 11.5 / 11 / 8.5 |
| 132x240 | 7 | 5 | 44 | 8.5 / 7.5 / 8.5 / 7 | 11.5 / 11 / 8.5 |
| 152x240 | 7 | 5 | 44 | 10 / 8 / 10 / 8 | 13.5 / 12.5 / 9.5 |
| 168x260 | 8 | 5 | 48 | 11 / 8.5 / 10.5 / 8 | 14 / 12.5 / 10 |
| 196x300 | 9 | 5 | 56 | 13.5 / 10.5 / 12.5 / 9.5 | 14.5 / 13.5 / 10.5 |
| 220x360 | 12 | 5 | 68 | 14.5 / 11 / 13.5 / 10.5 | 14.5 / 13.5 / 10.5 |

At 168×162 dp the 2×2 shows five rows. The 132×140 cover and 196×156 landscape cells show four. The 2×4 at 344×260 shows eight rows in every session. The 4×4 at 344×520 shows 13 rows with the extended-session footer and 14 during regular hours.

A hosted 168×360 cell with a reported height of 260 dp kept the five rows centered inside a 260 dp viewport. Grossly stale bounds can leave extra padding or trim the last row. Debug builds log raw dimensions, orientation, reported sizes, provider and resolved layout under `MVWidgetSize`. [Sizing and refresh behavior](../../refresh.md)

## Android verification

The APK uses version 0.1.9 and code 10. The build ran `verify`, `assemble-debug` and `instrumented-test`.

82 unit tests and 41 connected tests passed. Three separate instrumentation tests covered exact-alarm access, idle frames, and the Chinese system locale. Lint reported 0 errors, 74 warnings.

APK size is 12,903,622 bytes. SHA-256 is `5091bc81717a60150baed3d5b1c2d4fa91130fcb961627667a6c4ec97bbd21e8`.

| Idle screen | Rendered frames | Sample (ms) |
| --- | ---: | ---: |
| list | 0 | 8000 |
| detail | 0 | 8000 |
| detail-expanded | 0 | 8000 |
| pnl | 0 | 8000 |

## Alarm timing

The awake emulator used Android’s real alarm service, WorkManager, and connected-network constraint. A local quote fixture removed live HTTP variance. The clock advanced normally from a Monday regular session. Each one-minute trial waited a full interval. Each five-minute trial seeded the last attempt 280 seconds in the past and waited for the remaining 20 seconds.

Lateness measures the time from the refresh deadline to the worker writing the quote snapshot. The two samples per setting are independent runs. Alarm windows below come from the final run of `adb shell dumpsys alarm`. They describe the alarm scheduler’s permitted range. Delayed work can finish earlier.

| Access | Interval | First sample (ms late) | Final sample (ms late) | Alarm window |
| --- | ---: | ---: | ---: | --- |
| fallback | 1 min | 67 | 63 | `+44s982ms` |
| fallback | 5 min | 42 | 38 | `+14s989ms` |
| exact | 1 min | 28 | 25 | `0` |
| exact | 5 min | 15 | 12 | `0` |

With exact access, the app uses an exact wakeup alarm. Without access, an inexact wakeup alarm and delayed work submit the same expedited fetch. Android can downgrade expedited work when its quota runs out. Actual delivery on a sleeping phone also depends on Doze, network availability and launcher redraw. The design estimates for an awake phone are 1–5 seconds late with access and 5–45 seconds without access. These are estimates for live refreshes.

## Detail and Settings captures

| Interaction | Captures |
| --- | --- |
| NVDA 1D chart, rightward fling | [Before, Monday December 7](chart-before-fling.png) · [After, Friday December 4](chart-after-fling.png) |
| Stock Detail below My Position, above attribution | [News collapsed](news-collapsed.png) · [News expanded](news-expanded.png) |
| More → Settings → Widget refresh interval, one minute with access denied | [Exact-alarm hint](settings-exact-alarm-hint.png) |

The watchlist’s More menu has a second entry, Business News, between Edit Positions and Settings. Device tests opened articles from both entries and inspected the browser intents.

## Widget capture index

Each link opens a single PNG. Session columns show overnight, pre-market, after-hours, and regular trading. The inner portrait and 4×5 cover reference cells have overnight and regular captures.

| Build | Widget and dimensions | Language and theme | Overnight | Pre-market | After-hours | Regular |
| --- | --- | --- | --- | --- | --- | --- |
| before | 2×2 · 132×200 | en-dark | [overnight](before-2x2-132x200-overnight-en-dark.png) | [pre](before-2x2-132x200-pre-en-dark.png) | [post](before-2x2-132x200-post-en-dark.png) | [regular](before-2x2-132x200-regular-en-dark.png) |
| before | 2×2 · 132×200 | zh-light | [overnight](before-2x2-132x200-overnight-zh-light.png) | [pre](before-2x2-132x200-pre-zh-light.png) | [post](before-2x2-132x200-post-zh-light.png) | [regular](before-2x2-132x200-regular-zh-light.png) |
| before | 2×2 · 132×240 | en-dark | [overnight](before-2x2-132x240-overnight-en-dark.png) | [pre](before-2x2-132x240-pre-en-dark.png) | [post](before-2x2-132x240-post-en-dark.png) | [regular](before-2x2-132x240-regular-en-dark.png) |
| before | 2×2 · 132×240 | zh-light | [overnight](before-2x2-132x240-overnight-zh-light.png) | [pre](before-2x2-132x240-pre-zh-light.png) | [post](before-2x2-132x240-post-zh-light.png) | [regular](before-2x2-132x240-regular-zh-light.png) |
| before | 2×2 · 152×240 | en-dark | [overnight](before-2x2-152x240-overnight-en-dark.png) | [pre](before-2x2-152x240-pre-en-dark.png) | [post](before-2x2-152x240-post-en-dark.png) | [regular](before-2x2-152x240-regular-en-dark.png) |
| before | 2×2 · 152×240 | zh-light | [overnight](before-2x2-152x240-overnight-zh-light.png) | [pre](before-2x2-152x240-pre-zh-light.png) | [post](before-2x2-152x240-post-zh-light.png) | [regular](before-2x2-152x240-regular-zh-light.png) |
| before | 2×2 · 168×260 | en-dark | [overnight](before-2x2-168x260-overnight-en-dark.png) | [pre](before-2x2-168x260-pre-en-dark.png) | [post](before-2x2-168x260-post-en-dark.png) | [regular](before-2x2-168x260-regular-en-dark.png) |
| before | 2×2 · 168×260 | zh-light | [overnight](before-2x2-168x260-overnight-zh-light.png) | [pre](before-2x2-168x260-pre-zh-light.png) | [post](before-2x2-168x260-post-zh-light.png) | [regular](before-2x2-168x260-regular-zh-light.png) |
| before | 2×2 · 196×300 | en-dark | [overnight](before-2x2-196x300-overnight-en-dark.png) | [pre](before-2x2-196x300-pre-en-dark.png) | [post](before-2x2-196x300-post-en-dark.png) | [regular](before-2x2-196x300-regular-en-dark.png) |
| before | 2×2 · 196×300 | zh-light | [overnight](before-2x2-196x300-overnight-zh-light.png) | [pre](before-2x2-196x300-pre-zh-light.png) | [post](before-2x2-196x300-post-zh-light.png) | [regular](before-2x2-196x300-regular-zh-light.png) |
| before | 2×2 · 220×360 | en-dark | [overnight](before-2x2-220x360-overnight-en-dark.png) | [pre](before-2x2-220x360-pre-en-dark.png) | [post](before-2x2-220x360-post-en-dark.png) | [regular](before-2x2-220x360-regular-en-dark.png) |
| before | 2×2 · 220×360 | zh-light | [overnight](before-2x2-220x360-overnight-zh-light.png) | [pre](before-2x2-220x360-pre-zh-light.png) | [post](before-2x2-220x360-post-zh-light.png) | [regular](before-2x2-220x360-regular-zh-light.png) |
| after | 2×2 · 132×200 | en-dark | [overnight](after-2x2-132x200-overnight-en-dark.png) | [pre](after-2x2-132x200-pre-en-dark.png) | [post](after-2x2-132x200-post-en-dark.png) | [regular](after-2x2-132x200-regular-en-dark.png) |
| after | 2×2 · 132×200 | zh-light | [overnight](after-2x2-132x200-overnight-zh-light.png) | [pre](after-2x2-132x200-pre-zh-light.png) | [post](after-2x2-132x200-post-zh-light.png) | [regular](after-2x2-132x200-regular-zh-light.png) |
| after | 2×2 · 132×240 | en-dark | [overnight](after-2x2-132x240-overnight-en-dark.png) | [pre](after-2x2-132x240-pre-en-dark.png) | [post](after-2x2-132x240-post-en-dark.png) | [regular](after-2x2-132x240-regular-en-dark.png) |
| after | 2×2 · 132×240 | zh-light | [overnight](after-2x2-132x240-overnight-zh-light.png) | [pre](after-2x2-132x240-pre-zh-light.png) | [post](after-2x2-132x240-post-zh-light.png) | [regular](after-2x2-132x240-regular-zh-light.png) |
| after | 2×2 · 152×240 | en-dark | [overnight](after-2x2-152x240-overnight-en-dark.png) | [pre](after-2x2-152x240-pre-en-dark.png) | [post](after-2x2-152x240-post-en-dark.png) | [regular](after-2x2-152x240-regular-en-dark.png) |
| after | 2×2 · 152×240 | zh-light | [overnight](after-2x2-152x240-overnight-zh-light.png) | [pre](after-2x2-152x240-pre-zh-light.png) | [post](after-2x2-152x240-post-zh-light.png) | [regular](after-2x2-152x240-regular-zh-light.png) |
| after | 2×2 · 168×260 | en-dark | [overnight](after-2x2-168x260-overnight-en-dark.png) | [pre](after-2x2-168x260-pre-en-dark.png) | [post](after-2x2-168x260-post-en-dark.png) | [regular](after-2x2-168x260-regular-en-dark.png) |
| after | 2×2 · 168×260 | zh-light | [overnight](after-2x2-168x260-overnight-zh-light.png) | [pre](after-2x2-168x260-pre-zh-light.png) | [post](after-2x2-168x260-post-zh-light.png) | [regular](after-2x2-168x260-regular-zh-light.png) |
| after | 2×2 · 196×300 | en-dark | [overnight](after-2x2-196x300-overnight-en-dark.png) | [pre](after-2x2-196x300-pre-en-dark.png) | [post](after-2x2-196x300-post-en-dark.png) | [regular](after-2x2-196x300-regular-en-dark.png) |
| after | 2×2 · 196×300 | zh-light | [overnight](after-2x2-196x300-overnight-zh-light.png) | [pre](after-2x2-196x300-pre-zh-light.png) | [post](after-2x2-196x300-post-zh-light.png) | [regular](after-2x2-196x300-regular-zh-light.png) |
| after | 2×2 · 220×360 | en-dark | [overnight](after-2x2-220x360-overnight-en-dark.png) | [pre](after-2x2-220x360-pre-en-dark.png) | [post](after-2x2-220x360-post-en-dark.png) | [regular](after-2x2-220x360-regular-en-dark.png) |
| after | 2×2 · 220×360 | zh-light | [overnight](after-2x2-220x360-overnight-zh-light.png) | [pre](after-2x2-220x360-pre-zh-light.png) | [post](after-2x2-220x360-post-zh-light.png) | [regular](after-2x2-220x360-regular-zh-light.png) |
| after | 2×2 · 168×162 reference | en-dark | [overnight](after-2x2-reference-overnight-en-dark.png) | [pre](after-2x2-reference-pre-en-dark.png) | [post](after-2x2-reference-post-en-dark.png) | [regular](after-2x2-reference-regular-en-dark.png) |
| after | 2×2 · 168×162 reference | zh-light | [overnight](after-2x2-reference-overnight-zh-light.png) | [pre](after-2x2-reference-pre-zh-light.png) | [post](after-2x2-reference-post-zh-light.png) | [regular](after-2x2-reference-regular-zh-light.png) |
| after | 2×2 · 132×140 cover | en-dark | [overnight](after-2x2-cover-overnight-en-dark.png) | [pre](after-2x2-cover-pre-en-dark.png) | [post](after-2x2-cover-post-en-dark.png) | [regular](after-2x2-cover-regular-en-dark.png) |
| after | 2×2 · 132×140 cover | zh-light | [overnight](after-2x2-cover-overnight-zh-light.png) | [pre](after-2x2-cover-pre-zh-light.png) | [post](after-2x2-cover-post-zh-light.png) | [regular](after-2x2-cover-regular-zh-light.png) |
| after | 2×2 · 152×180 cover | en-dark | [overnight](after-2x2-cover-4x5-overnight-en-dark.png) |   |   | [regular](after-2x2-cover-4x5-regular-en-dark.png) |
| after | 2×2 · 152×180 cover | zh-light | [overnight](after-2x2-cover-4x5-overnight-zh-light.png) |   |   | [regular](after-2x2-cover-4x5-regular-zh-light.png) |
| after | 2×2 · 168×200 portrait | en-dark | [overnight](after-2x2-inner-portrait-overnight-en-dark.png) |   |   | [regular](after-2x2-inner-portrait-regular-en-dark.png) |
| after | 2×2 · 168×200 portrait | zh-light | [overnight](after-2x2-inner-portrait-overnight-zh-light.png) |   |   | [regular](after-2x2-inner-portrait-regular-zh-light.png) |
| after | 2×2 · 196×156 landscape | en-dark | [overnight](after-2x2-inner-overnight-en-dark.png) | [pre](after-2x2-inner-pre-en-dark.png) | [post](after-2x2-inner-post-en-dark.png) | [regular](after-2x2-inner-regular-en-dark.png) |
| after | 2×2 · 196×156 landscape | zh-light | [overnight](after-2x2-inner-overnight-zh-light.png) | [pre](after-2x2-inner-pre-zh-light.png) | [post](after-2x2-inner-post-zh-light.png) | [regular](after-2x2-inner-regular-zh-light.png) |
| after | 2×4 · 344×260 | en-dark | [overnight](after-2x4-tall-wide-overnight-en-dark.png) | [pre](after-2x4-tall-wide-pre-en-dark.png) | [post](after-2x4-tall-wide-post-en-dark.png) | [regular](after-2x4-tall-wide-regular-en-dark.png) |
| after | 2×4 · 344×260 | zh-light | [overnight](after-2x4-tall-wide-overnight-zh-light.png) | [pre](after-2x4-tall-wide-pre-zh-light.png) | [post](after-2x4-tall-wide-post-zh-light.png) | [regular](after-2x4-tall-wide-regular-zh-light.png) |
| after | 4×4 · 344×520 | en-dark | [overnight](after-4x4-tall-wide-overnight-en-dark.png) | [pre](after-4x4-tall-wide-pre-en-dark.png) | [post](after-4x4-tall-wide-post-en-dark.png) | [regular](after-4x4-tall-wide-regular-en-dark.png) |
| after | 4×4 · 344×520 | zh-light | [overnight](after-4x4-tall-wide-overnight-zh-light.png) | [pre](after-4x4-tall-wide-pre-zh-light.png) | [post](after-4x4-tall-wide-post-zh-light.png) | [regular](after-4x4-tall-wide-regular-zh-light.png) |
