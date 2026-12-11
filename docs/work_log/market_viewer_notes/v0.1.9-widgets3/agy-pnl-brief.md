You are the UI designer for Android app market_viewer (repo /home/zyin/dev/market_viewer, Kotlin + Jetpack Compose). Model gemini-4-neon-high. DESIGN ONLY: write docs under docs/design/ only. Do NOT modify app source code or tests, do NOT commit, do NOT push, do not kill other processes. Another agent (Codex) is concurrently implementing round 8d/8e in app source; do not touch those files.

Task (Zhuo via 幕僚长, 2:54 AM ET Dec 10): new requirements for the 持仓明细 (holdings detail) table on the P&L page. Code: src/android/app/src/main/java/info/zhuoyin/marketviewer/PortfolioScreen.kt (current table, sort menu "排序" at top-right lines ~57-90 and header labels ~143-153), Portfolio.kt, Positions.kt; design docs docs/design/pnl.md. Keep the current table layout/visual style (colors, fonts, row heights) and ADD:

1) Columns
- Split share count and average cost (now shown under the ticker) into their own columns.
- Each P&L % (当日, 年初至今, 开仓以来) gets its own column, separate from the dollar P&L.
- Default order: 代码 (locked) | 持股数量 | 均价 | 价格 | 持仓市值 | 当日盈亏 | 当日% | 年初至今盈亏 | 年初至今% | 开仓以来盈亏 | 开仓以来%.
- English labels in en (propose exact en/zh strings).
2) Edit button: opens a column list (sheet). Each column has a checkbox to show/hide. Up/down controls reorder columns; up = further left. 代码 locked and gray.
3) Reorder by dragging: long-press a column header and drag to a new position; order saves automatically.
4) Resize by dragging: long-press the gap/divider between columns and drag to resize that column; width saves automatically; sensible min/max widths.
5) Sorting: tap a header sorts ascending, tap again descending; sort saves automatically. Show a sort indicator (▴/▾).
6) Horizontal scroll: when columns don't fit, table scrolls horizontally with 代码 frozen on the left. 代码 can never be moved and is shown gray.
7) Auto-shrink: when a number is too large for its cell, shrink its font to fit (min readable size, then what?).
8) REMOVE the "排序" (Sort) button in the top-right of the P&L page. Sorting only by tapping a column header. Old sort state is rememberSaveable (not persisted) — specify sensible migration if any saved state exists (e.g. default sort by 代码 ascending? describe current default).
Persist visibility, order, widths and sort in DataStore (specify key, schema, validation/migration, e.g. unknown column ids, locked symbol always first & visible).
Disambiguate gestures: long-press header = drag reorder; long-press divider = resize; tap = sort. Specify thresholds, haptics, visual feedback, accessibility actions for reorder/resize.
Tests: Fold cover and inner widths, zh and en; unit tests persistence + sort; instrumented tests edit sheet, header tap-to-sort, drag-reorder, resize, frozen-column horizontal scroll; idle frames 0 on P&L page.
Shots: defaults at cover and inner widths zh+en; column-edit sheet; reordered layout; resized column; horizontally scrolled with 代码 frozen; sorted column with indicator.

Deliverables:
- docs/design/round8f-pnl-columns.md (full spec: column ids, labels, default widths min/max, gestures, persistence schema, sort migration, test plan, shot list).
- Optional HTML/PNG mockups docs/design/mockups/round8f-pnl-* (defaults cover/inner zh/en, edit sheet).
- Summary at /home/zyin/market_viewer_notes/v0.1.9-widgets3/agy-pnl-summary.md.
Use installed skills if helpful.
