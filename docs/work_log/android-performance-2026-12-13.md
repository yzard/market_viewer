# Android performance review · 2026-12-13

The review covered the watchlist, quote refresh, portfolio editing and intraday crosshair. Long pressing a watchlist row or its change badge opens the existing editor. The list uses the visible symbol to keep its place when a header is present.

## Fold 8 measurements

A separate test installation used 80 synthetic NMS symbols with 150 prices per quote and a fixed clock at 2026-12-07 16:00 UTC. The table reports the median elapsed time per batch across eight batches on the same phone. Both runs produced the same checksum.

| Work per batch | Before | After |
| --- | ---: | ---: |
| 30 reads of store.state.first() | 457.4 ms | 159.0 ms |
| 100 headerSchedule calls | 295.8 ms | 15.5 ms |

The store reuses a single parsed snapshot until the encoded value changes and moves state mapping off the UI thread. The header stops at the first US venue, falling back to the first available venue. The measurements cover these changes only. They exclude network latency, frame rendering and later table and text measurement changes.

## Other changes and follow-up

Quote refresh shares the batch result before acquiring individual request slots. Symbol maps replace repeated scans. The lot editor indexes visible rows for dragging and computes per-symbol ordinals once per list. The chart searches sorted timestamps and indexes candles and trades. These paths have no measured end-to-end speedup yet.

For further work, trace frame times during a live refresh and a long drag on both displays. Check memory use of the chart indexes and text measurement cache with a large watchlist before expanding caching.
