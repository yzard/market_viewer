ADD-ON for the same v0.1.6 design pass (fold into round5-v016.md / widgets.md / language.md as needed; do NOT rewrite earlier sections from scratch):

Physical Z Fold 8 retest of 0.1.5 found these UI issues — decide and document (strings/dp), add mockups only if helpful:

1. Widget Undo empty row is an implementation bug; no design change.
2. Landscape detail Yahoo source footer clipped — confirm footer must be fully visible or cleanly scrollable; note in detail.md / round5.
3. 2x2 / 2x4: last visible row cut in half. Prefer heights/padding that end on a WHOLE row. A small peek is OK only if it clearly reads as scrollable (e.g. ≥12 dp of next row + scroll pill). Give the exact overnight and regular rowHeightDp + maxVisibleFullRows formula so Codex can implement. Update widgets.md § denser rows.
4. Long company names on 2x2 ellipsize (e.g. "Space Exploration Technologies" → "Space Exploration Tec…"). Confirm ellipsis is acceptable for 2x2 (and 2x4 if needed); document the decision in widgets.md. Prefer single-line ellipsis over wrapping.
5. Removed-snackbar duration → Long / 6–8 s. Spec the duration in milliseconds in round5.
6. Two-pane portrait collapsed "Stocks" header: when list is scrolled, a half-visible row shows through. Spec a solid (or opaque blur) header background using design tokens (surface color + elevation/scrim) so content never shows through. Exact color token / alpha.

Append decisions to docs/design/round5-v016.md (or create it if missing) under a "Fold-8 polish" section. Mention in agy-summary.md.

7. COMPACT 2x2 / 2x4 — DROP OVERNIGHT LINE (Zhuo)
On 2x2 and 2x4 widgets, drop the per-row Overnight second line ("☾ Overnight 667.57 -0.27%") to reclaim space so tickers aren't cramped and the last row isn't half-cut. Keep ticker, price, regular-change capsule. 4x4 KEEPS the overnight line.
Decide and document in widgets.md + round5-v016.md:
- Option A: overnight text gone entirely on 2x2/2x4 (recommended default unless you prefer B).
- Option B: a tiny moon glyph/tag inline with the ticker or capsule, NO second line.
Give exact overnight and regular rowHeightDp for 2x2/2x4 after the change, maxVisibleFullRows (must end on a whole row; peek only if ≥12 dp and clearly scrollable), padding, and whether the scroll pill stays. Mockups: widget-2x2-compact-{dark,light}, widget-2x4-compact-{dark,light}, and keep a 4x4 overnight mockup for contrast. Report expected visible row counts overnight and regular for Pixel and Fold cover/inner.

8. 2x2 CORNER-SAFE SPACING (Zhuo)
On 2x2, pull the ticker column and the sparkline closer together so content moves inward. The widget's rounded corners (One UI is large, roughly 24–28 dp+) must not clip the ticker on the left or the price on the right, including the top and bottom rows near the corners. Specify: the horizontal inset rule derived from the corner radius (use system_app_widget_background_radius on API 31+ and give a fallback dp), the ticker↔sparkline gap, the sparkline width, the price column width, and the top/bottom inset for rows next to the corners. Add a mockup widget-2x2-corners-{dark,light} showing a 28 dp corner overlay. Document the result in widgets.md and round5-v016.md.

9. INCREMENTAL REALTIME (Zhuo) — append to refresh-v016.md and docs/refresh.md outline
On every foreground tick: fetch ONLY the live quote batch (and optionally the latest chart point / last-sale). Do NOT refetch full chart history, key statistics, 52W, or other static fields. Merge price/change/last-sale into the already-loaded snapshot. UI updates only the affected bits (row price/change/sparkline, detail header quote, last candle/point, position P&L); never rebuild the watchlist, remount detail, or redraw the whole chart. Unchanged quote → no-op. Document the fetch-vs-reuse table and the merge rule for the last 1D candle.

9b. INCREMENTAL REALTIME — REDRAW WHEN NEEDED (Zhuo clarification)
Default = incremental merge. But if a new point would be clipped, mis-scaled, or misleading (sharp spike/drop outside current chart scale), rescale axes and redraw the visible path. Document the trigger (e.g. new high/low outside padded range by X%, or axis-label change). Unchanged quote = no-op; small in-scale move = last-point merge; out-of-scale = rescale/redraw.
