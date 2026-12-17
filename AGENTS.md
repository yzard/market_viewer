# Market Viewer

Start from the affected screen or widget. For a stale price, trace the symbol through [source selection](docs/data-sources.md), [session scheduling](docs/market-schedule.md) and [refresh](docs/refresh.md). Replay the same symbol, timestamp, exchange time zone and response before and after a fix. Distinguish a closed market from a failed fetch.

For layout changes, consult the relevant [design section](docs/design/README.md). Check selection and scroll position across cover and inner displays. For motion, inspect the transition and interruption as well as the final frame. Use anonymized holdings in screenshots.

Run `./build_android.sh verify` from the root for Android changes. Use `./build_android.sh instrumented-test` for device behavior when the emulator is available. If a device or live source is unavailable, run the independent checks and state what remains unverified. Treat earlier screenshot reports as evidence for their recorded versions.
