Implement round 8f (P&L holdings table) for market_viewer (repo /home/zyin/dev/market_viewer). Implementer: Codex gpt-6.2-astra. LOCAL ONLY: do not push, do not add remotes, keep version 0.1.9 (versionCode 10). Do not kill the pre-existing interactive agy pid 215925. Make sure every emulator/container/process you start exits. Build on the current local tip (which includes the round 8d/8e work); do not revert 8d/8e.

Spec: docs/design/round8f-pnl-columns.md (agy). Follow it; if infeasible, choose the closest robust option and document why.

Requirements (Zhuo via 幕僚长, 2:54–3:03 AM ET Dec 10) for the 持仓明细 (holdings detail) table on the P&L page. Keep the current table layout/style and add:
1) Columns: split share count and average cost (now under the ticker) into their own columns; each P&L % (当日, YTD, since open) gets its own column separate from the dollar P&L. Default order: 代码 (locked) | 持股数量 | 均价 | 价格 | 持仓市值 | 当日盈亏 | 当日% | <YTD $> | <YTD %> | <open $> | <open %>.
2) Edit button opening a column list: checkbox show/hide per column; up/down reorder (up = further left); 代码 locked and gray.
3) Reorder by dragging: long-press a column header and drag; order saves automatically.
4) Resize by dragging: long-press the gap/divider between columns and drag; width saves automatically; sensible min/max widths.
5) Sorting: tap header = ascending, tap again = descending; sort saves automatically; show indicator.
6) Horizontal scroll when columns don't fit, with 代码 frozen on the left; 代码 can never be moved and is shown gray.
7) Auto-shrink: when a number is too large for its cell, shrink its font to fit.
8) REMOVE the top-right "排序" / "Sort" button on the P&L page (and its dropdown). Sorting only by tapping a column header. Migrate any saved sort state sensibly (old state was rememberSaveable only, default market value descending).
Persist visibility, order, widths and sort in DataStore.

FINAL LABELS (Zhuo, 3:02 AM) — apply everywhere: table headers, column-edit sheet, and any summary cards/tiles that use these labels:
- zh: YTD dollar column "YTD盈亏"; YTD % column "YTD%"; since-open dollar column "开仓盈亏"; since-open % column "开仓%". (Replace 年初至今盈亏 / 开仓以来盈亏 where they are column labels.)
- en: YTD dollar column "YTD P&L"; since-open dollar column "Since open"; % columns "YTD %" and "Since open %".
Each label in ONE string resource reused by header + edit sheet + summary card. After implementing, grep for 年初至今盈亏 and 开仓以来盈亏 in src/ and report any remaining occurrences and why.

Tests: Fold cover and inner widths, zh and en. Unit tests for persistence and sort. Instrumented tests for the edit sheet, header tap-to-sort, drag-reorder, resize, frozen-column horizontal scroll. Idle frames 0 on the P&L page. ./build_android.sh verify, assemble-debug, instrumented-test green, lint 0 errors. Rebuild dist/android/debug/market-viewer-0.1.9-debug.apk.

Shots (PNG < 300 KB) to ~/market_viewer_notes/v0.1.9-widgets3/shots/ (alongside the 8d/8e shots) with MANIFEST.md updated:
- table at defaults, cover and inner widths, zh and en
- column-edit sheet
- a reordered layout
- a resized column
- a horizontally scrolled layout with 代码 frozen
- a sorted column showing its indicator
Also keep/produce the 8d/8e shots if missing: 2x2 before(56b6088)/after at Fold-tall sizes, reference/cover; swipe paging before/after; news entry collapsed/expanded; Settings exact-alarm hint.

Commit design doc first (if uncommitted), then implementation, then evidence. Final message: tip + commits, APK size + sha256, test counts, lint, idle, labels applied (list), sort-button removal + migration, persistence schema, shot list, git status -sb, processes.
