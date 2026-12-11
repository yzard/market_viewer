You are the IMPLEMENTER (agy, model gemini-4-neon-high) for Android app market_viewer (repo /home/zyin/dev/market_viewer, Kotlin + Jetpack Compose). Round 8h. Base: local tip 53aba5d (round 8g). Keep version 0.1.9 (versionCode 10). LOCAL ONLY: do not push, do not add remotes. Do not kill the pre-existing interactive agy pid 215925. Make sure every emulator/container/process you start exits (stop the emulator when done). Use your installed skills where helpful.

Design spec by Claude Code (read fully and follow; if something is infeasible or contradictory, choose the closest robust option and document why in your final message):
- docs/design/round8h-crosshair-axis-overlap.md
- reference mockups + composition script: docs/design/mockups/round8h/ (compose_merged_evidence.py, lots-r8h-merged-evidence-*.png)

Tasks:
1) Crosshair label overlaps right-axis TICK labels (still broken after 8g). Evidence: ~/market_viewer_notes/v0.1.9-pnl-opendate/shots/chart-r8g-after-crosshair-today-cover-zh.png: the white crosshair price pill "139.31" covers the top half of the gray right-axis tick "138.20".
   Requirement: while the crosshair is held, the crosshair price label must not overlap ANY right-axis tick label or the last-price/reference tag, on cover (345dp) and inner (1100dp) widths, zh and en, for 1D today and historical days, and for CandleChart (1M etc.). Per the design: hide any axis tick whose label box (inflated by 2dp) intersects a visible gutter tag box; move DayChart tick labels out of the cached backdrop into the live pass (grid lines stay in the backdrop); expose AxisTicksKey semantics; unit tests sweeping crosshair positions at/near each tick, between ticks, top/bottom clamp (DayChart + CandleChart); instrumented sweep test holding the crosshair across the plot. Idle frames must stay 0.
2) Merged-lots evidence image: compose lots-r8h-merged-evidence-{cover|inner}-{zh|en}.png (4 files, each < 300 KB) per the design §2. Verify the numbers against the actual app data / test fixture: NVDA lots 115.00×100 (2024-06-03), 118.00×40 (2025-03-14), 180.00×20 (2026-02-10) -> 160 shares; (11500+4720+3600)/160 = 19,820/160 = 123.875 -> $123.88; earliest date 2024/06/03. If the real values differ, use the real values and report the difference.
   KNOWN MOCKUP DEFECT to fix: in docs/design/mockups/round8h/lots-r8h-merged-evidence-cover-zh.png the amber line "均价 19,820 ÷ 160 = 123.875 → $123.88（四舍五入到分）" is clipped at the right border of the calculation card. Make sure no text in any of the 4 evidence images is clipped (shrink font, widen card or wrap the line).
3) Date format: DO NOT CHANGE. The edit table compact tier zh yy/MM/dd vs P&L yyyy/MM/dd is by design (round8g-lots-edit-table.md §6.2).

Order of commits (separate commits, local, English imperative messages):
1. Commit the round 8h design docs and mockups (docs/design/round8h-*.md, docs/design/mockups/round8h/*).
2. Implementation + tests.
3. Screenshots/evidence (docs/screenshots/v0.1.9-crosshair2/).

Build/test: ./build_android.sh verify, assemble-debug, instrumented-test (Pixel 6 API 35 Docker emulator, America/New_York) must be green; lint 0 errors; idle frames 0 (detail after scrub, list, P&L, 编辑持仓). Rebuild dist/android/debug/market-viewer-0.1.9-debug.apk and report size + SHA-256.

Shots (each PNG < 300 KB; zooms may be larger if needed but prefer < 300 KB): write to ~/market_viewer_notes/v0.1.9-crosshair2/ and also docs/screenshots/v0.1.9-crosshair2/ in the repo (same content), with a MANIFEST.md in each. Per design §1.6: before (53aba5d) and after, crosshair held NEAR a right-axis tick, at cover and inner widths, zh and en, for 1D today, 1D historical day and 1M candle: chart-r8h-{before|after}-crosshair-{today|history|1m}-{cover|inner}-{zh|en}.png plus 3x zoom crops of the right-axis gutter area (-zoom) proving no overlap. Same crosshair x for before and after. Plus the 4 merged-lots evidence images.

Final message (English): tip + commits; APK size + SHA-256; test counts (unit, connected), lint, idle frames; how far ahead of origin (git status -sb); shot list; crosshair fix explanation (how tick labels moved out of backdrop); per-after-shot chip text / hidden tick / visible ticks; merged-lots numbers verification; date format note; caveats; processes (list remaining claude/agy/codex/emulator/docker you started, confirm pid 215925 untouched).

