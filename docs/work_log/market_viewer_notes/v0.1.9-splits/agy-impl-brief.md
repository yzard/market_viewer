You are the IMPLEMENTER (agy, model gemini-4-neon-high) for Android app market_viewer (repo /home/zyin/dev/market_viewer, Kotlin + Jetpack Compose). Round 8i (stock split handling). Base: local tip 52f9dfd (round 8h). Keep version 0.1.9 (versionCode 10). LOCAL ONLY: do not push, do not add remotes. Do not kill the pre-existing interactive agy pid 215925. Make sure every emulator/container/process you start exits (stop the emulator/docker when done). Use your installed skills where helpful. Never read, modify or reset Zhuo's real holdings or real app data on any device; emulator/test fixtures only.

Design spec by Claude Code (read fully and follow; if something is infeasible or contradictory, choose the closest robust option and document why in your final message):
- docs/design/round8i-split-handling.md (uncommitted, written by Claude)
- investigation of previous behavior: ~/market_viewer_notes/v0.1.9-splits/claude-investigation.md

Requirement (Zhuo): 「帮我确定下在编辑仓位时, 不要按当时买入时间之后的所有分拆股票算多少股票, 当时用户输入多少就是多少, 如果已有的仓位那天经历了拆股, 那么自动编辑已有的仓位自动算股票拆股和合股并保存」
Target (幕僚长's interpretation): (1) 编辑持仓 save stores exactly the typed quantity and cost; no conversion by splits/reverse splits after the lot's 持仓日期. (2) Already-saved lots are automatically adjusted (shares x ratio, cost / ratio, total cost unchanged) and persisted when the stock later splits/reverse-splits after the save; per lot.

Implement per the design: Lot.basisDate field, splitCutoff/entered/redated/splitTradeDate helpers, Lot.adjust lower bound, checkSplits due/earliest by splitCutoff, U1-U6 stamps in LotTable, remove the 3 immediate checkSplits() calls in LotTable, shim keeps basisDate, unit tests T1-T15, instrumented tests I1-I4, PositionFlowTest update, doc fixes in §5. Defaults marked "pending confirmation" in design §11 (M1 migration, same-day rule) are implemented as the design states; do not change them.

Order of commits (separate commits, local, English imperative messages):
1. Commit the round 8i design doc (docs/design/round8i-split-handling.md, plus mockups if any).
2. Implementation + tests.
3. Screenshots/evidence (docs/screenshots/v0.1.9-splits/).

Build/test: ./build_android.sh verify, assemble-debug, instrumented-test (Pixel 6 API 35 Docker emulator, America/New_York) must be green; lint 0 errors; report idle frames if measured. Rebuild dist/android/debug/market-viewer-0.1.9-debug.apk and report size + SHA-256.

Screenshots (design §8; each PNG < 300 KB; emulator, test data only):
- lots-r8i-typed-{cover|inner}-{zh|en}.png : 编辑持仓 showing NVDA lot entered as 10 @ 1,184.00 with 持仓日期 2024-06-03, saved value = typed value, no split marker, although a 10:1 split on 2024-06-10 (fake test source) is active and checkSplits() ran.
- lots-r8i-split-before-{cover|inner}-{zh|en}.png and lots-r8i-split-after-{cover|inner}-{zh|en}.png : a saved lot before and after a split that happens after saving (NVDA 2:1 -> 20 @ 180.00 becomes 40 @ 90.00; AAPL 1:4 reverse -> 40 @ 210.40 becomes 10 @ 841.60), split markers after; total cost unchanged (state the store-asserted totals).
- optional lots-r8i-split-history-cover-{zh|en}.png (拆股记录 dialog).
Write them to ~/market_viewer_notes/v0.1.9-splits/ and docs/screenshots/v0.1.9-splits/ (same content), with MANIFEST.md in each.

Final message (English): tip + commits; APK size + SHA-256; test counts (unit, connected), lint; git status -sb (ahead of origin); shot list with what each shows; summary of code changes (file:line); which I1 path (picker text input or fallback) was used; deviations from design; caveats/open questions; processes (list remaining claude/agy/codex/emulator/docker you started, confirm pid 215925 untouched); confirm nothing pushed.

