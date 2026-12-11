NOTE: agy failed Google OAuth twice (timeout). You are the designer doing this design pass instead. Same constraints: NEVER git push, no remote changes, docs only, leave uncommitted.

You are designing a follow-up to market_viewer widgets. Repo /home/zyin/dev/market_viewer, local tip 8144017 (version 0.1.9, versionCode 10). No git tags exist, so this continues as 0.1.9.

CRITICAL: NEVER run git push. Do not add or change remotes. Docs only under docs/design/**. Leave files uncommitted. Prefer your installed skills. Write /home/zyin/market_viewer_notes/v0.1.9-widgets/design-summary.md when done.

Read docs/design/round8-v019.md §1 (width-fit ladder L0–L4), docs/design/widgets.md §3.6, widget_row.xml, and StockWidget.kt.

## Change 1 — Sparkline never dropped
Zhuo: 2×2 must keep its sparkline at every size, including the 168 dp reference width and the cover size.
- Remove any ladder step that hides the sparkline (current L2, L3, and L4 in round8-v019.md) for 2×2 AND for all sizes. The sparkline must never be dropped.
- If space is tight, shrink fonts or spacing instead. A smaller sparkline width is acceptable only as a last resort; if you use it, say so and give the minimum width.
- Symbol, session quote, sparkline and regular price block must all stay visible.
- Keep fonts as large as possible, keep whole rows, and stay corner-safe (system_app_widget_background_radius, existing hInset/vInset).
- Cover 2×2 (132 dp / 152 dp) currently falls to L4 stacked. Decide a same-line solution that still shows the sparkline, shrinking type/gaps. If cover literally cannot fit symbol + session quote + sparkline + price on one line, state the minimum sizes and propose the least-bad same-line compromise (do not reintroduce stacked session-under-symbol unless it is the only way AND the sparkline stays — prefer shrinking). Document exact font sp, gaps, sparkline size per width tier and per device (Pixel ref 168×162, Fold cover 132×140 and 152×180, Fold inner).
- Update the ladder table: remaining levels may drop session % or glyph only, never the sparkline, never stack in a way that removes the sparkline.

## Change 2 — Right-align the session quote
On 2×2, 2×4 and 4×4, the overnight/pre/post quote (moon/sun glyph + session price + % where shown) currently sits right after the symbol on the left. Make the session quotes form one right-aligned column that ends at the same right edge on every row, just before the sparkline, so the numbers line up vertically across rows.
- Rows without an extended print leave that column empty and must not shift the sparkline.
- Symbol stays on the left. Order stays: symbol, session quote, sparkline, regular price block.
- 4×4 keeps the company name on line 2, unless it conflicts; say if it does.
- Specify column widths (fixed width reserved for the session-quote column based on worst-case content at the chosen level), alignment (end), and how rows without a print reserve the space.
- Update ladder tests expectations.

Mockups both themes, PNG < 300 KB, headless Chrome:
- widget-2x2-sparkline-sessioncol-overnight-{dark,light} at 168dp
- widget-2x2-cover-sparkline-overnight-dark
- widget-2x4-sessioncol-overnight-{dark,light}
- widget-4x4-sessioncol-overnight-dark (company on line 2)
Optional pre/post if easy.

Add a short section to round8-v019.md (or a new docs/design/round8b-widget-columns.md) and update widgets.md. Update README index.
