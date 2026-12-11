# Idle redraw on the Pixel 6

The v0.1.7 watchlist drew 481 frames in eight seconds after a successful poll returned the cached quote. The same screen drew zero frames after the fix.

| Debug build | Screen | Frames | Elapsed | Frames per second |
| --- | --- | ---: | ---: | ---: |
| v0.1.7, app source at `db9f02a` | Watchlist | 481 | 8.000 s | 60.125 |
| v0.1.7 plus the static dot, `8c33bc9` | Watchlist | 0 | 8.000 s | 0 |
| v0.1.8 | Watchlist | 0 | 8.000 s | 0 |
| v0.1.8 | Stock detail | 0 | 8.000 s | 0 |

## Cause

The list and detail both use `LiveStatus`. While the market was active, the green dot continuously animated its opacity. That animation kept requesting frames between polls. The static 5 dp dot removes those requests.

The initial quote placeholders and chart skeleton still animate during loading. Their loading branches leave the composition when the request finishes. The display clock still wakes at minute boundaries.

## Measurement

1. Start the repository's Pixel 6 API 35 Docker emulator in America/New_York.
2. Set Android's animator duration scale to 1 before launching the app.
3. Load a fixed NVDA quote and freeze the market clock at December 7, 2026, 03:56:10 EST.
4. Open the watchlist in airplane mode and wait for the foreground poll to return the identical quote.
5. Allow two seconds for the screen to settle.
6. Reset the package counters with `adb shell dumpsys gfxinfo info.zhuoyin.marketviewer reset`.
7. Wait eight seconds without touching the screen.
8. Read `Total frames rendered` from the same package's `dumpsys gfxinfo` output.
9. On v0.1.8, open NVDA detail and repeat the measurement after its chart loads.

The test uses Android's real frame clock. Android measures elapsed time separately from the injected market clock. The eight-second window falls between overnight polls. A successful poll, enabled animations, and at most two frames per screen are test assertions.

Run `MARKET_CAPTURE_SUITES=idleFrames ./build_android.sh screenshots` to repeat the probe. The instrumentation entrypoint also runs it. These measurements cover app frames on the emulator. They do not measure CPU use, power draw, or physical-device performance.
