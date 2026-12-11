You are the INVESTIGATOR (Claude Code) for Android app market_viewer (repo /home/zyin/dev/market_viewer, Kotlin + Jetpack Compose). Round 8i (stock splits / reverse splits). Base: local tip 52f9dfd (round 8h), version 0.1.9 (versionCode 10), local only.
READ-ONLY INVESTIGATION: do NOT modify app source, tests or docs in the repo, do NOT git commit, do NOT push, do not kill other processes (leave the pre-existing interactive agy pid 215925 alone). Do not touch Zhuo's real holdings or real app data on any device. Use your installed skills where helpful.

Zhuo's own words (12/10 8:02 AM ET):
「帮我确定下在编辑仓位时, 不要按当时买入时间之后的所有分拆股票算多少股票, 当时用户输入多少就是多少, 如果已有的仓位那天经历了拆股, 那么自动编辑已有的仓位自动算股票拆股和合股并保存」

幕僚长's interpretation (asked Zhuo to correct if wrong):
1. 编辑持仓 save stores exactly the quantity and cost price the user typed. Even if the stock split or reverse-split after the lot's position date, the save must NOT convert the typed numbers by those splits.
2. For already-saved lots, if the stock later splits or reverse-splits (effective date after the lot was saved), the app automatically adjusts that lot's share count and cost price, total cost unchanged, and persists the change. Splits and reverse splits both handled, each lot separately.

Find out how the CURRENT code handles splits. Answer precisely, with file:line citations and short code excerpts:
A) 编辑持仓 save (the 4-column lots table: 代码, 成本价, 数量, 持仓日期; per-lot rows): when the user saves, does the code rescale the entered qty/cost by splits whose effective date is after the lot's 持仓日期? Or store as typed? Also when the edit screen LOADS existing lots, does it show raw stored values or split-adjusted values? Is there any import/migration path that adjusts?
B) For stored lots: when a new split/reverse split takes effect after saving, does the app adjust the stored shares and cost and PERSIST it back to storage? Or does it only adjust at display / P&L / market-value computation time (on the fly)? Where does split data come from (backend endpoint, Yahoo/other, local cache)? What triggers the adjustment (app open, refresh, WorkManager, backend)? Is there any persisted "applied splits" marker / per-lot adjustment record / split history table? Are reverse splits handled? Per-lot vs merged-symbol differences? Any notion of lot date vs save timestamp (is there a savedAt / updatedAt column)?
C) Where prices come from and whether chart/quote prices are split-adjusted (relevant because P&L compares price with cost).
D) Compare with the interpretation 1 and 2 above: MATCHES / DIFFERS for each, and why.
E) Note ambiguities in Zhuo's wording factually (e.g. 「如果已有的仓位那天经历了拆股」: does 那天 mean the lot's 持仓日期 or the day the split happens; splits that happened between the lot date and the save time; saved lots whose lot date is before a split that happened before saving) without resolving product decisions.

Write the full factual report to /home/zyin/market_viewer_notes/v0.1.9-splits/claude-investigation.md (create the directory if needed), and also print a concise version in your final message.

