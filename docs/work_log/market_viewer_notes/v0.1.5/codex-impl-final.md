Market Viewer v0.1.5 is committed on local `main` at `1ee89da`. The working tree is clean. All three requested build commands passed, and the task’s emulators and containers are stopped.

[Debug APK](/home/zyin/dev/market_viewer/dist/android/debug/market-viewer-0.1.5-debug.apk) · Version code `6` · 12,278,114 bytes  
SHA-256 `f041d102a4aae00b61ec6d5a73b9466070209d9def4d6e6630000bf6af5990bf`

Both installed APKs matched that hash. Verification recorded 59 passing JVM tests, 20 passing instrumented tests, zero skipped tests, and lint with 0 errors and 43 warnings.

### Widget measurements

Counts below are full rows. Each v0.1.5 overnight widget also showed part of the next row. Pixel measurements include the divider.

| Pinned Pixel widget | Content height, overnight / regular | Measured pixels, overnight / regular | Overnight rows, before → after | Regular rows after |
|---|---|---|---|---:|
| 2×2 | 33 / 35 dp | 88 / 93–94 px | 3 → 5 | 6 |
| 2×4 | 33 / 35 dp | 88 / 93–94 px | 3 → 5 | 6 |
| 4×4 | 37 / 37 dp | 98–99 / 98–99 px | 6 → 10 | 11 |

The design reference canvases measured 4 / 4 / 7 full rows overnight and 4 / 4 / 8 during regular hours. Below 152 dp tall, small and medium rows use 32 dp, measuring 32–33 px at mdpi and 97–98 px at xxhdpi with the divider.

For the tight Fold cover, the estimated counts are 3 / 3 / 6 overnight and 4 / 4 / 6 regular. Inner portrait gives 5 / 5 / 9 in both sessions. Inner landscape gives 3 / 3 / 7 overnight and 4 / 4 / 7 regular. One design estimate differs: the 180 dp cover cell fits four regular rows plus a peek. Five rows require 177 dp, and the specified padding leaves 169 dp.

### Reorder and fold behavior

More → Edit Watchlist opens the drag handles and red remove buttons. Drops and removals commit immediately to the ordered DataStore watchlist and notify every pinned widget. Undo restores the removed ticker at its previous position. Search appends to the end. Moving NVDA from fourth to first updated the app and pinned widget, and the order survived both force-stop and reboot.

Two panes require at least 480 dp of height. Widths of 600–839 dp qualify with an absent, flat, or half-open folding feature. Widths of 840 dp and above qualify directly. The API 35 foldable AVD exercised closed, half-open, and open states, with a cover-size override and native inner portrait and landscape dimensions. NVDA stayed selected across folding and rotation. The scroll test restored the GOOG row to exactly the same screen bounds. Physical Samsung One UI validation remains outstanding.

### Evidence and commits

The [capture manifest](/home/zyin/market_viewer_notes/v0.1.5/MANIFEST.md) records ET times, methods, and density measurements. The [4 before shots](/home/zyin/market_viewer_notes/v0.1.5/before), [22 after shots](/home/zyin/market_viewer_notes/v0.1.5/after), and [6 comparisons](/home/zyin/market_viewer_notes/v0.1.5/compare) are also committed in the repository.

| Commit | Change |
|---|---|
| `c02a559` | Design documents and mockups |
| `eed6873` | Denser widgets and measurement tests |
| `3c1a014` | Watchlist reorder |
| `603dbdf` | Two-pane layout and fold continuity |
| `1ee89da` | Version bump, captures, and manifest |
