Review (do not implement) the widget design for market_viewer follow-up in /home/zyin/dev/market_viewer. Local tip includes 6e5962f "Record widget sparkline and session-column design". Version stays 0.1.9 (versionCode 10).

CRITICAL: NEVER git push. Do not change remotes. Do NOT edit Kotlin. If you adjust the design, edit only docs/design/** (prefer docs/design/round8b-widget-columns.md). Leave uncommitted if you change docs. Prefer installed skills. Write /home/zyin/market_viewer_notes/v0.1.9-widgets/agy-review.md when done: confirm or list adjustments.

the designer produced the design because a previous agy run failed OAuth. Review:
- docs/design/round8b-widget-columns.md
- round8-v019.md §1.7
- widgets.md §3.6
- mockups widget-2x2-sparkline-sessioncol-*, widget-2x2-cover-sparkline-*, widget-2x4-sessioncol-*, widget-4x4-sessioncol-*

Zhuo's requirements:
1. 2×2 must keep its sparkline at every size, including 168 dp reference and cover. Remove ladder steps that hide the sparkline for all sizes. If tight, shrink fonts or spacing. Smaller sparkline only as last resort. Symbol, session quote, sparkline and regular price block all stay visible. Keep fonts as large as possible, whole rows, corner-safe.
2. Right-align the session quote (glyph + session price + % where shown) on 2×2, 2×4, 4×4 so they form one column ending at the same right edge just before the sparkline. Rows without an extended print leave the column empty and must not shift the sparkline. Order: symbol, session quote, sparkline, regular price block. 4×4 keeps company name on line 2 unless conflict.

OVERRIDE already given to Codex: do not drop cents from the session price. the designer L6 for 132 dp cover compacts session price to whole dollars. Prefer full-precision by shrinking fonts / narrower sparkline. If impossible, session price under the sparkline rather than dropping cents.

In your review say explicitly: CONFIRMED, or ADJUSTED with the exact changes. Especially decide the 132 dp cover: full-precision shrink vs session-under-sparkline. Do not invent a cents-dropping compact price.
