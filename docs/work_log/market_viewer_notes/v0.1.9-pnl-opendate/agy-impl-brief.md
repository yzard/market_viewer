You are the IMPLEMENTER (agy, model gemini-4-neon-high) for Android app market_viewer (repo /home/zyin/dev/market_viewer, Kotlin + Jetpack Compose, RemoteViews widgets). Base: local tip f497711. Keep version 0.1.9 (versionCode 10). LOCAL ONLY: do not push, do not add remotes. Do not kill the pre-existing interactive agy pid 215925. Make sure every emulator/container/process you start exits (stop the emulator when done). Use your installed skills where helpful.

Design specs by Claude Code (read ALL fully and follow them; if something is infeasible or contradictory, choose the closest robust option and document why in your final message):
- docs/design/round8g-pnl-open-date.md  (P&L 持仓明细 table: remove open-date line under ticker so rows are single line; compact rows 56->48dp; new 开仓日期/Opened column right after 均价; in 编辑列 sheet; sortable chronologically; 代码 locked/gray/frozen; pnlTable.v1 schema 1->2 migration inserting open_date after avg_cost)
- docs/design/round8g-lots-edit-table.md (编辑持仓 becomes 4-column table 代码|成本价|数量|持仓日期 with empty bottom entry row (magnifier search in 代码 cell, inline cost/qty, date picker defaulting to today); position date always mandatory; positions become lots; positions.v2; migration from single positions losing nothing; P&L merges lots per ticker: weighted avg cost, earliest date, per-lot split adjustment, per-lot YTD/since-open)
- docs/design/round8g-edit-table-entry-reorder-delete.md (magnifier pick converts entry row into a lot row and a new empty entry row appears at bottom; per-row reorder drag handle and delete button (Undo snackbar), entry row has neither; order persisted)
- docs/design/round8g-2x2-fonts-spacing.md (2x2 widget: use horizontal gap between symbol and session price to enlarge fonts of the whole row; tighten vertical spacing inside rows; keep 4–5 rows, 5-row cap on tall cells, small cover may stay 4; keep no footer, session icon, right-aligned session column before sparkline, sparkline every size, full-precision prices)
- docs/design/round8g-chart-sort-fixes.md (crosshair overlaps right-axis last-price label while scrubbing -> hide last-price tag/Now while scrubbing; P&L sort: third tap on same header restores default 持仓市值 descending and saves; define third-tap on the default column; chart offset right after a swipe on cover -> settled state correct, transition not broken)

Order of commits (separate commits, local):
1. Commit the round 8g design docs and mockups (docs/design/round8g-*.md, docs/design/mockups/*round8g*) first.
2. Implementation + tests.
3. Screenshots/evidence.
Commit messages in English, imperative.

Build/test: ./build_android.sh verify, assemble-debug, instrumented-test (Pixel 6 API 35 Docker emulator, America/New_York) must be green; lint 0 errors; idle frames 0 (list, detail, P&L, 编辑持仓). Rebuild dist/android/debug/market-viewer-0.1.9-debug.apk. Unit tests must include: pnlTable migration, chronological open-date sort, sort cycle with third-tap reset; lot merge, weighted average, earliest date, per-lot split adjustment, positions v1->v2 migration, always-last entry row after symbol pick, order persistence, deleting a single lot. Instrumented tests as the specs list.

Shots (each PNG < 300 KB): write to ~/market_viewer_notes/v0.1.9-pnl-opendate/shots/ and also docs/screenshots/v0.1.9-pnl-opendate/ in the repo (same content), with a MANIFEST.md in each. Include:
- P&L table zh and en at cover width (345dp, below 600dp) and inner width (1100dp): default table; 编辑列 sheet showing 开仓日期; sorted by 开仓日期; horizontally scrolled with 代码 frozen.
- 编辑持仓 table incl. the empty bottom row; magnifier search; date picker open; P&L page with one ticker having multiple lots (merged row) plus the edit table holding those multiple lots; the new empty bottom row under a newly added position row; reorder handle and delete button on each row; a reordered list. zh and en.
- 2x2 widget before (f497711) and after at reference, cover and tall Fold sizes incl. 132x200, 132x240, 152x240, 168x260, 196x300, 220x360 and the real Fold sizes 257x217 (inner) and 272x234 (cover), zh and en where earlier sets had them.
- Detail chart crosshair held, before and after, at cover and inner widths.
- Chart after a swipe: mid-transition and settled frames.
Before shots for the 2x2 can be produced by building f497711 in a git worktree (do not disturb main) or reusing recorded captures of f497711 if byte-identical.

Final message (English): tip + commits; APK size + SHA-256; test counts (unit, connected, other), lint, idle frames; how far ahead of origin (git status -sb); shot list; migration details; the 2x2 font sizes and row counts per window; why the widget list scrolls; crosshair fix; sort cycle rule; chart swipe fix; caveats; processes.
