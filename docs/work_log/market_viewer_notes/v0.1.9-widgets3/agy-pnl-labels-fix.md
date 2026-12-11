Fix-up for docs/design/round8f-pnl-columns.md (and round8f mockups) in /home/zyin/dev/market_viewer. DESIGN DOCS ONLY: do not modify app source/tests, do not commit, do not push, do not kill other processes (another agent, Codex, is implementing 8d/8e in app source).

Apply Zhuo's FINAL P&L column labels everywhere in the spec and mockups (tables, ASCII art, edit-sheet diagrams, string tables, shot lists, conformance checklist):
- zh: YTD dollar column "YTD盈亏" (was 年初至今盈亏); YTD % column "YTD%" (was 年初至今%). Since-open dollar column "开仓盈亏" (was 开仓以来盈亏); since-open % column "开仓%" (was 开仓以来%).
- en: YTD dollar column "YTD P&L"; since-open dollar column "Since open"; % columns "YTD %" and "Since open %".
Scope: table headers, column-edit sheet, sort indicators, and any summary cards/tiles that use these labels (e.g. GainTiles "YTD" / "Since Open") — for summary cards, state explicitly whether the tile labels change to the same final labels (recommended: yes, for consistency) and list the string resources. Keep each label in ONE string resource reused by header + edit sheet + summary card.
Do not change unrelated prose that describes the concept "year to date" unless it is a UI label.
Also: confirm whether the spec's "Unified Table Everywhere" (replacing the <600dp stacked card layout with the horizontally scrollable table) is consistent with "keep the current table layout"; note it clearly.
When done, grep the doc for 年初至今盈亏 and 开仓以来盈亏 and report remaining occurrences. Append a short note to /home/zyin/market_viewer_notes/v0.1.9-widgets3/agy-pnl-summary.md.
